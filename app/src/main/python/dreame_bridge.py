"""The bridge between the Kotlin app and the Dreame cloud.

Every public function returns a JSON string, so the Kotlin side only has to parse
text. The Dreame cloud protocol itself is Tasshack's code in `dreame_cloud/`
(MIT, see NOTICE.md there); this file only calls it and picks out the values the
app needs. The property and action numbers (siid/piid/aiid) come from the same
project's tables and were each checked against a real r2469x robot.

The app calls these functions one at a time, never in parallel.
"""
import base64
import json
import sys
import types

_cloud = None
_did = None

# (name, siid, piid) read on every refresh.
STATUS_PROPERTIES = [
    ("state", 2, 1),
    ("error", 2, 2),
    ("battery", 3, 1),
    ("charging", 3, 2),
    ("status", 4, 1),
    ("cleaning_time", 4, 2),  # minutes
    ("cleaned_area", 4, 3),  # square metres
    ("task_status", 4, 7),
]

# (name, siid, piid). The brush and filter numbers are laid out in an unusual order
# upstream (hours at piid 1 for the brushes, percent at piid 1 for the filter);
# the values below are the ones that matched the real robot.
LEVEL_PROPERTIES = [
    ("clean_water_tank", 27, 1),
    ("dirty_water_tank", 27, 2),
    ("dust_bag", 27, 3),
    ("detergent", 27, 4),
    ("low_water_warning", 4, 41),
    ("main_brush_percent", 9, 2),
    ("main_brush_hours", 9, 1),
    ("side_brush_percent", 10, 2),
    ("side_brush_hours", 10, 1),
    ("filter_percent", 11, 1),
    ("filter_hours", 11, 2),
    ("sensors_percent", 16, 1),
]

SHORTCUT_LIST = (4, 48)  # property: JSON list with id, base64 name and a state
SHORTCUT_COMMAND = (4, 8)  # action: query command GET_COMMAND_BY_ID
START_CUSTOM = (4, 1)  # action: start a shortcut
PAUSE = (2, 2)  # action
RESUME = (2, 1)  # action: the upstream "start", which continues a paused task (checked on a real robot)
RETURN_TO_DOCK = (3, 1)  # action
LOCATE = (7, 1)  # action: the robot says "I am here"
STATUS_PIID = 1  # of siid 4
COMMAND_PIID = 10  # of siid 4
SHORTCUT_STATUS_VALUE = 25  # DreameVacuumStatus.SHORTCUT


def _json(**values):
    return json.dumps(values)


def _install_miio_stub():
    """protocol.py imports python-miio for its local-network class, which the app never uses."""
    if "miio.miioprotocol" in sys.modules:
        return
    miio = types.ModuleType("miio")
    miioprotocol = types.ModuleType("miio.miioprotocol")

    class MiIOProtocol:
        pass

    miioprotocol.MiIOProtocol = MiIOProtocol
    miio.miioprotocol = miioprotocol
    sys.modules["miio"] = miio
    sys.modules["miio.miioprotocol"] = miioprotocol


def _guard(function):
    """Turn any failure into a plain error code. The text of the error is dropped on
    purpose: it could contain addresses or account details."""

    def wrapper(*args, **kwargs):
        try:
            return function(*args, **kwargs)
        except Exception as error:  # noqa: BLE001
            return _json(ok=False, error="failed", kind=type(error).__name__)

    wrapper.__name__ = function.__name__
    return wrapper


def _read(properties):
    """Read several properties in one request. Returns {name: value or None}, or None when the cloud did not answer."""
    result = _cloud.send(
        "get_properties",
        [{"did": _did, "siid": siid, "piid": piid} for _, siid, piid in properties],
    )
    if not result or len(result) != len(properties):
        return None
    return {
        name: (item.get("value") if item.get("code") == 0 else None)
        for (name, _, _), item in zip(properties, result)
    }


def _action(siid_aiid, parameters=None):
    reply = _cloud.send(
        "action",
        {"did": _did, "siid": siid_aiid[0], "aiid": siid_aiid[1], "in": parameters or []},
    )
    return reply if isinstance(reply, dict) else None


def _command_result(reply):
    if reply is None:
        return _json(ok=False, error="unreachable")
    code = reply.get("code")
    return _json(ok=code == 0, error=None if code == 0 else "rejected", code=code)


def _not_logged_in():
    return _json(ok=False, error="not_logged_in")


@_guard
def login(country, email, password):
    """Log in and pick the robot. Returns its name and model, never an id."""
    global _cloud, _did
    _install_miio_stub()
    from dreame_cloud.protocol import DreameVacuumDreameHomeCloudProtocol

    cloud = DreameVacuumDreameHomeCloudProtocol(email.strip(), password, "dreame", country.strip().lower())
    if not cloud.login():
        return _json(ok=False, error="wrong_credentials" if cloud._auth_failed else "unreachable")

    response = cloud.get_devices()
    records = ((response or {}).get("page") or {}).get("records") or []
    vacuums = [record for record in records if ".vacuum." in str(record.get("model", ""))]
    if not vacuums:
        return _json(ok=False, error="no_robot")
    device = vacuums[0]

    # The app's own wrapper in protocol.py sets the device id on the cloud object the same way.
    cloud._did = str(device["did"])
    if not cloud.get_device_info():
        return _json(ok=False, error="unreachable")

    _cloud, _did = cloud, cloud._did
    name = device.get("customName") or (device.get("deviceInfo") or {}).get("displayName") or ""
    return _json(ok=True, name=name, model=device.get("model"), online=bool(device.get("online")))


@_guard
def logout():
    global _cloud, _did
    _cloud, _did = None, None
    return _json(ok=True)


@_guard
def status():
    if _cloud is None:
        return _not_logged_in()
    values = _read(STATUS_PROPERTIES)
    if values is None:
        return _json(ok=False, error="unreachable")
    return _json(ok=True, **values)


@_guard
def levels():
    if _cloud is None:
        return _not_logged_in()
    values = _read(LEVEL_PROPERTIES)
    if values is None:
        return _json(ok=False, error="unreachable")
    return _json(ok=True, **values)


@_guard
def shortcuts():
    """The shortcuts in the order the robot lists them, with a flag for the one that is running."""
    if _cloud is None:
        return _not_logged_in()
    result = _cloud.send(
        "get_properties",
        [{"did": _did, "siid": SHORTCUT_LIST[0], "piid": SHORTCUT_LIST[1]}],
    )
    if not result:
        return _json(ok=False, error="unreachable")
    if result[0].get("code") != 0:
        return _json(ok=False, error="not_supported")
    return _json(ok=True, shortcuts=parse_shortcut_list(result[0].get("value")))


def parse_shortcut_list(raw):
    if not raw:
        return []
    shortcuts = []
    for item in json.loads(raw):
        shortcuts.append(
            {
                "id": item["id"],
                "name": base64.decodebytes(item["name"].encode("utf8")).decode("utf-8"),
                # "0" and "1" mean the shortcut is running or paused, as in the upstream integration.
                "running": item.get("state") in ("0", "1"),
            }
        )
    return shortcuts


@_guard
def shortcut_details(shortcut_id):
    """What a shortcut does: one entry per step, in order."""
    if _cloud is None:
        return _not_logged_in()
    reply = _action(
        SHORTCUT_COMMAND,
        [
            {
                "piid": COMMAND_PIID,
                "value": json.dumps(
                    {"cmd": "GET_COMMAND_BY_ID", "params": {"id": int(shortcut_id)}}, separators=(",", ":")
                ),
            }
        ],
    )
    out = (reply or {}).get("out")
    if not out or not out[0].get("value"):
        return _json(ok=False, error="unreachable" if reply is None else "no_details")
    return _json(ok=True, steps=parse_shortcut_steps(out[0]["value"]))


def parse_shortcut_steps(raw):
    steps = []
    for task in json.loads(raw):
        for item in task:
            steps.append(
                {
                    # -1 is the whole house, -2 a zone drawn on the map, anything else a room number.
                    "target": item[0],
                    "suction": item[1],
                    "water": item[2],
                    "passes": item[3],
                    "mode": item[4],
                }
            )
    return steps


@_guard
def start_shortcut(shortcut_id):
    if _cloud is None:
        return _not_logged_in()
    return _command_result(
        _action(
            START_CUSTOM,
            [
                {"piid": STATUS_PIID, "value": SHORTCUT_STATUS_VALUE},
                {"piid": COMMAND_PIID, "value": str(int(shortcut_id))},
            ],
        )
    )


@_guard
def pause():
    if _cloud is None:
        return _not_logged_in()
    return _command_result(_action(PAUSE))


@_guard
def resume():
    if _cloud is None:
        return _not_logged_in()
    return _command_result(_action(RESUME))


@_guard
def return_to_dock():
    if _cloud is None:
        return _not_logged_in()
    return _command_result(_action(RETURN_TO_DOCK))


@_guard
def locate():
    if _cloud is None:
        return _not_logged_in()
    return _command_result(_action(LOCATE))
