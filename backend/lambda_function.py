"""
Night Walk — single-Lambda backend (Python 3.12, ap-south-1).
Actions: health, create, extend, confirm, location, status, ack, escalate, help.
No dependencies beyond bundled boto3. Twilio via stdlib urllib.
"""
import decimal
import json
import os
import re
import secrets
import time
import urllib.error
import urllib.parse
import urllib.request
from base64 import b64encode

import boto3
from boto3.dynamodb.conditions import Key
from botocore.exceptions import ClientError

TABLE_NAME = os.environ.get("TABLE_NAME", "NightWalkTrips")
TWILIO_SID = os.environ.get("TWILIO_SID", "")
TWILIO_TOKEN = os.environ.get("TWILIO_TOKEN", "")
TWILIO_FROM = os.environ.get("TWILIO_FROM", "")
CONTACT_PAGE_URL = os.environ.get("CONTACT_PAGE_URL", "").rstrip("/")
ESCALATION_GAP = int(os.environ.get("ESCALATION_GAP", "120"))
SCHEDULER_ROLE_ARN = os.environ.get("SCHEDULER_ROLE_ARN", "")
IST_OFFSET = 19800  # UTC -> Asia/Kolkata (seconds)

dynamodb = boto3.resource("dynamodb")
scheduler = boto3.client("scheduler")
lambda_client = boto3.client("lambda")
table = dynamodb.Table(TABLE_NAME)

_PERMISSION_DONE = False
_ACCOUNT = None


# ---------- helpers ----------
def _json_default(o):
    if isinstance(o, decimal.Decimal):
        return int(o) if o == o.to_integral_value() else float(o)
    return str(o)


def _resp(status, payload):
    return {
        "statusCode": status,
        "headers": {
            "Content-Type": "application/json",
            "Access-Control-Allow-Origin": "*",
            "Access-Control-Allow-Headers": "Content-Type",
        },
        "body": json.dumps(payload, default=_json_default),
    }


def _now():
    return int(time.time())


def _ist(ts):
    """Format epoch as '11:47 PM IST'."""
    return time.strftime("%I:%M %p", time.gmtime(int(ts) + IST_OFFSET)) + " IST"


def _account():
    global _ACCOUNT
    if _ACCOUNT is None:
        _ACCOUNT = boto3.client("sts").get_caller_identity()["Account"]
    return _ACCOUNT


def _ensure_invoke_permission(fn_arn):
    """No-op by design: EventBridge Scheduler invokes Lambda through its own
    execution role (lambda:InvokeFunction), which authorizes same-account
    calls. Lambda resource policies reject Scheduler service principals
    ("The provided principal was invalid"), so we do not add one here.
    The scheduler role's invoke-nightwalk policy is attached at deploy time.
    """
    return


def _schedule_escalation(fn_arn, trip_id, run_at, step, attempt=0):
    """One-time 'at()' schedule that re-invokes this Lambda at run_at (IST)."""
    when = time.strftime("%Y-%m-%dT%H:%M:%S", time.gmtime(int(run_at) + IST_OFFSET))
    suffix = str(int(run_at))
    name = "nw-{}-{}-{}".format(trip_id, step, suffix)[:64]
    _ensure_invoke_permission(fn_arn)
    scheduler.create_schedule(
        Name=name,
        GroupName="default",
        ScheduleExpression="at({})".format(when),
        ScheduleExpressionTimezone="Asia/Kolkata",
        FlexibleTimeWindow={"Mode": "OFF"},
        Target={
            "Arn": fn_arn,
            "RoleArn": SCHEDULER_ROLE_ARN,
            "Input": json.dumps(
                {"action": "escalate", "tripId": trip_id, "attempt": attempt}
            ),
        },
        ClientToken="{}-{}-{}".format(trip_id, step, suffix)[:64],
    )
    print("scheduled:", name, "@", when, "IST")


def _xml_escape(s):
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def _twilio_request(path, payload):
    if not (TWILIO_SID and TWILIO_TOKEN and TWILIO_FROM):
        print("twilio not configured (env vars missing)")
        return False
    data = urllib.parse.urlencode(payload).encode()
    auth = b64encode("{}:{}".format(TWILIO_SID, TWILIO_TOKEN).encode()).decode()
    req = urllib.request.Request(
        "https://api.twilio.com/2010-04-01/Accounts/{}/{}".format(TWILIO_SID, path),
        data=data,
        headers={"Authorization": "Basic " + auth},
    )
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status < 300
    except urllib.error.HTTPError as e:
        print("twilio HTTP", e.code, e.read()[:400])
        return False
    except Exception as e:
        print("twilio error:", e)
        return False


def _twilio_call(to, text):
    return _twilio_request(
        "Calls.json", {"To": to, "From": TWILIO_FROM, "Twiml": "<Response><Say voice=\"alice\">{}</Say></Response>".format(_xml_escape(text))}
    )


def _twilio_sms(to, text):
    return _twilio_request("Messages.json", {"To": to, "From": TWILIO_FROM, "Body": text})


def _trip(trip_id):
    r = table.get_item(Key={"tripId": trip_id})
    return r.get("Item")


def _by_token(token):
    r = table.query(
        IndexName="token-index",
        KeyConditionExpression=Key("token").eq(token),
        Limit=1,
    )
    items = r.get("Items") or []
    return items[0] if items else None


def _set_status(trip_id, status, ttl):
    table.update_item(
        Key={"tripId": trip_id},
        UpdateExpression="SET #s = :s, #t = :t",
        ExpressionAttributeNames={"#s": "status", "#t": "ttl"},
        ExpressionAttributeValues={":s": status, ":t": int(ttl)},
        ConditionExpression="attribute_exists(tripId)",
    )


def _alert_text(trip):
    name = trip.get("traveler", "Someone")
    parts = [
        "Night Walk alert. {} has not confirmed arriving home. Deadline was {}.".format(
            name, _ist(trip.get("deadline", _now()))
        )
    ]
    lat, lng, ts = trip.get("lastLat"), trip.get("lastLng"), int(trip.get("lastTs", 0))
    if lat is not None and ts and (_now() - ts) < 7200:
        parts.append(
            "Last known location {:.5f}, {:.5f} at {}. Map: https://maps.google.com/?q={},{}".format(
                float(lat), float(lng), _ist(ts), lat, lng
            )
        )
    else:
        parts.append("No recent location update from their phone.")
    if CONTACT_PAGE_URL and trip.get("token"):
        parts.append(
            "Open {}?token={} and tap I'VE GOT THIS to stop these alerts.".format(
                CONTACT_PAGE_URL, trip["token"]
            )
        )
    parts.append("If you cannot reach them, call 112.")
    return " ".join(parts)


# ---------- actions ----------
def do_health(data, fn_arn):
    return _resp(200, {"ok": True, "service": "nightwalk", "table": TABLE_NAME})


def do_create(data, fn_arn):
    name = str(data.get("traveler", "")).strip()[:60] or "Traveller"
    contacts = []
    for c in (data.get("contacts") or [])[:3]:
        cname = str(c.get("name", "")).strip()[:40] or "Contact"
        phone = re.sub(r"[\s\-()]", "", str(c.get("phone", "")))
        if re.match(r"^\+[1-9]\d{7,14}$", phone):
            contacts.append({"name": cname, "phone": phone})
    if not contacts:
        return _resp(400, {"error": "need >=1 contact in E.164 format, e.g. +919876543210"})
    try:
        duration = max(1, min(int(data.get("durationMin", 45)), 180))
    except (TypeError, ValueError):
        duration = 45
    home_lat = home_lng = None
    if data.get("homeLat") is not None and data.get("homeLng") is not None:
        try:
            home_lat, home_lng = float(data.get("homeLat")), float(data.get("homeLng"))
            if not (-90 <= home_lat <= 90 and -180 <= home_lng <= 180):
                raise ValueError
        except (TypeError, ValueError):
            return _resp(400, {"error": "invalid homeLat/homeLng"})
    now = _now()
    deadline = now + duration * 60
    trip_id = secrets.token_urlsafe(9).replace("_", "-")
    token = secrets.token_urlsafe(18).replace("_", "-")
    item = {
        "tripId": trip_id,
        "token": token,
        "traveler": name,
        "contacts": contacts,
        "contactIdx": 0,
        "status": "active",
        "deadline": deadline,
        "homeAddress": str(data.get("homeAddress", ""))[:120],
        "created": now,
        "ttl": deadline + 86400,  # auto-delete 24h after deadline
    }
    if home_lat is not None:
        item["homeLat"] = home_lat
        item["homeLng"] = home_lng
    table.put_item(Item=item)
    _schedule_escalation(fn_arn, trip_id, deadline, "base")
    out = {"tripId": trip_id, "token": token, "deadline": deadline}
    if CONTACT_PAGE_URL:
        out["pageUrl"] = "{}?token={}".format(CONTACT_PAGE_URL, token)
    return _resp(200, out)


def do_extend(data, fn_arn):
    trip_id = str(data.get("tripId", ""))[:64]
    try:
        minutes = max(1, min(int(data.get("minutes", 15)), 120))
    except (TypeError, ValueError):
        minutes = 15
    now = _now()
    new_deadline = now + minutes * 60
    try:
        table.update_item(
            Key={"tripId": trip_id},
            UpdateExpression="SET #s = :s, deadline = :d, #t = :t",
            ExpressionAttributeNames={"#s": "status", "#t": "ttl"},
            ExpressionAttributeValues={
                ":s": "active",
                ":d": new_deadline,
                ":t": new_deadline + 86400,
            },
            ConditionExpression="attribute_exists(tripId)",
        )
    except ClientError:
        return _resp(404, {"error": "trip not found"})
    try:
        _schedule_escalation(fn_arn, trip_id, new_deadline, "ext")
    except ClientError as e:
        print("extend schedule warning:", e)
    return _resp(200, {"ok": True, "deadline": new_deadline})


def do_confirm(data, fn_arn):
    """'I'm home' — ends the trip; escalations stop; TTL 24h."""
    trip_id = str(data.get("tripId", ""))[:64]
    try:
        _set_status(trip_id, "ended", _now() + 86400)
    except ClientError as e:
        print("confirm update error:", e)
        return _resp(404, {"error": "trip not found"})
    return _resp(200, {"ok": True, "status": "ended"})


def do_location(data, fn_arn):
    trip_id = str(data.get("tripId", ""))[:64]
    try:
        lat, lng = float(data.get("lat")), float(data.get("lng"))
        if not (-90 <= lat <= 90 and -180 <= lng <= 180):
            raise ValueError
    except (TypeError, ValueError):
        return _resp(400, {"error": "invalid lat/lng"})
    try:
        table.update_item(
            Key={"tripId": trip_id},
            UpdateExpression="SET lastLat = :la, lastLng = :lo, lastTs = :ts",
            ExpressionAttributeValues={
                ":la": lat,
                ":lo": lng,
                ":ts": _now(),
            },
            ConditionExpression="attribute_exists(tripId)",
        )
    except ClientError:
        return _resp(404, {"error": "trip not found"})
    return _resp(200, {"ok": True})


def do_status(data, fn_arn):
    """Contact page fetch by token. 404 = expired/invalid (TTL-deleted)."""
    token = str(data.get("token", ""))[:64]
    trip = _by_token(token)
    if not trip:
        return _resp(404, {"error": "link expired or invalid"})
    return _resp(
        200,
        {
            "traveler": trip.get("traveler", "Someone"),
            "status": trip.get("status", "active"),
            "deadline": int(trip.get("deadline", 0)),
            "lastLat": float(trip["lastLat"]) if trip.get("lastLat") is not None else None,
            "lastLng": float(trip["lastLng"]) if trip.get("lastLng") is not None else None,
            "lastTs": int(trip.get("lastTs", 0)),
            "ackedAt": int(trip.get("ackedAt", 0)),
        },
    )


def do_ack(data, fn_arn):
    """Contact tapped 'I've got this' — stops the chain instantly."""
    token = str(data.get("token", ""))[:64]
    trip = _by_token(token)
    if not trip:
        return _resp(404, {"error": "link expired or invalid"})
    now = _now()
    try:
        table.update_item(
            Key={"tripId": trip["tripId"]},
            UpdateExpression="SET #s = :s, ackedAt = :a, #t = :t",
            ExpressionAttributeNames={"#s": "status", "#t": "ttl"},
            ExpressionAttributeValues={":s": "acked", ":a": now, ":t": now + 86400},
            ConditionExpression="attribute_exists(tripId)",
        )
    except ClientError as e:
        print("ack update error:", e)
        return _resp(404, {"error": "trip not found"})
    return _resp(200, {"ok": True, "traveler": trip.get("traveler", "them")})


def do_help(data, fn_arn):
    """'Help now' — bypass the wait, escalate immediately."""
    trip_id = str(data.get("tripId", ""))[:64]
    trip = _trip(trip_id)
    if not trip:
        return _resp(404, {"error": "trip not found"})
    # Force past-deadline so escalate proceeds right now
    try:
        table.update_item(
            Key={"tripId": trip_id},
            UpdateExpression="SET deadline = :d",
            ExpressionAttributeValues={":d": _now() - 1},
            ConditionExpression="attribute_exists(tripId)",
        )
    except ClientError:
        return _resp(404, {"error": "trip not found"})
    return do_escalate({"tripId": trip_id, "attempt": 0}, fn_arn)


def do_escalate(data, fn_arn):
    """Chain step: notify next contact, schedule the one after. Idempotent."""
    trip_id = str(data.get("tripId", ""))[:64]
    attempt = int(data.get("attempt", 0) or 0)
    trip = _trip(trip_id)
    if not trip:
        return _resp(200, {"stopped": "missing"})
    if trip.get("status") in ("ended", "acked"):
        return _resp(200, {"stopped": trip.get("status")})
    now = _now()
    deadline = int(trip.get("deadline", 0))
    if now < deadline - 1:
        # Deadline was extended after this schedule was armed — re-arm at new deadline.
        _schedule_escalation(fn_arn, trip_id, deadline, "wait")
        return _resp(200, {"rescheduled": deadline})
    contacts = trip.get("contacts") or []
    idx = int(trip.get("contactIdx", 0))
    if idx >= len(contacts):
        _set_status(trip_id, "exhausted", now + 86400)
        return _resp(200, {"stopped": "all_contacts_notified"})
    contact = contacts[idx]
    text = _alert_text(trip)
    ok = _twilio_call(contact.get("phone", ""), text)
    if not ok and attempt < 3:
        # Twilio hiccup: retry THIS contact in 30s (max 3), never wedge the chain.
        try:
            _schedule_escalation(fn_arn, trip_id, now + 30, "retry{}".format(attempt + 1), attempt + 1)
        except ClientError as e:
            print("retry schedule failed:", e)
        return _resp(200, {"retry": attempt + 1, "contact": contact.get("name")})
    # SMS: best-effort (trial accounts in India may be DLT-gated — logged, never blocking)
    _twilio_sms(contact.get("phone", ""), text)
    idx += 1
    try:
        table.update_item(
            Key={"tripId": trip_id},
            UpdateExpression="SET contactIdx = :i, lastAlertAt = :t",
            ExpressionAttributeValues={":i": idx, ":t": now},
            ConditionExpression="attribute_exists(tripId)",
        )
    except ClientError:
        return _resp(200, {"stopped": "missing"})
    if idx < len(contacts):
        try:
            _schedule_escalation(fn_arn, trip_id, now + ESCALATION_GAP, "c{}".format(idx))
        except ClientError as e:
            print("next schedule failed:", e)
    print("notified:", contact.get("name"), "idx:", idx, "of", len(contacts))
    return _resp(
        200,
        {"notified": contact.get("name"), "nextPending": idx < len(contacts)},
    )


# ---------- entry ----------
HANDLERS = {
    "health": do_health,
    "create": do_create,
    "extend": do_extend,
    "confirm": do_confirm,
    "location": do_location,
    "status": do_status,
    "ack": do_ack,
    "help": do_help,
    "escalate": do_escalate,
}


def lambda_handler(event, context):
    fn_arn = getattr(context, "invoked_function_arn", "") or ""
    method = "POST"
    rc = event.get("requestContext") or {}
    http = rc.get("http") or {}
    method = http.get("method", "POST")
    if method == "OPTIONS":
        return _resp(204, {})
    data = event
    body = event.get("body")
    if isinstance(body, str) and body:
        try:
            data = json.loads(body)
        except ValueError:
            return _resp(400, {"error": "invalid JSON body"})
    action = str(data.get("action", "")).lower()
    handler = HANDLERS.get(action)
    if not handler:
        return _resp(400, {"error": "unknown action", "known": sorted(HANDLERS)})
    try:
        return handler(data, fn_arn)
    except ClientError as e:
        if e.response.get("Error", {}).get("Code") == "ConditionalCheckFailedException":
            return _resp(404, {"error": "trip not found"})
        print("ClientError:", e)
        return _resp(500, {"error": "dynamodb error"})
    except Exception as e:
        print("ERROR:", type(e).__name__, e)
        import traceback

        traceback.print_exc()
        return _resp(500, {"error": "internal"})
