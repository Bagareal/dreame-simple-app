"""Tests for dreame_bridge.py with a fake cloud, so no robot and no network are needed.

Run from the repository root:  python3 -m unittest discover -s tests/python
"""
import base64
import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "python"))

import dreame_bridge as bridge  # noqa: E402


class FakeCloud:
    def __init__(self, replies):
        self.replies = replies
        self.sent = []

    def send(self, method, parameters, *args, **kwargs):
        self.sent.append((method, parameters))
        reply = self.replies.get(method)
        return reply(parameters) if callable(reply) else reply


def encode(name):
    return base64.b64encode(name.encode("utf-8")).decode("ascii")


class BridgeTest(unittest.TestCase):
    def setUp(self):
        bridge._did = "123"

    def use(self, **replies):
        bridge._cloud = FakeCloud(replies)
        return bridge._cloud

    def test_nothing_works_before_login(self):
        bridge._cloud = None
        for call in (bridge.status, bridge.levels, bridge.shortcuts, bridge.pause, bridge.resume, bridge.return_to_dock, bridge.locate):
            self.assertEqual(json.loads(call())["error"], "not_logged_in")

    def test_status_reads_every_property_by_name(self):
        values = [13, 0, 100, 1, 14, 0, 0, 0]
        self.use(get_properties=[{"code": 0, "value": v} for v in values])
        result = json.loads(bridge.status())
        self.assertTrue(result["ok"])
        self.assertEqual(result["state"], 13)
        self.assertEqual(result["battery"], 100)
        self.assertEqual(result["cleaned_area"], 0)

    def test_status_marks_unreadable_values_as_null(self):
        replies = [{"code": 0, "value": 6}] + [{"code": -1}] * 7
        self.use(get_properties=replies)
        result = json.loads(bridge.status())
        self.assertEqual(result["state"], 6)
        self.assertIsNone(result["battery"])

    def test_status_reports_an_unreachable_cloud(self):
        self.use(get_properties=None)
        self.assertEqual(json.loads(bridge.status())["error"], "unreachable")

    def test_shortcut_list_decodes_names_and_running_flag(self):
        raw = json.dumps(
            [
                {"id": 32, "name": encode("Camere"), "state": "0"},
                {"id": 33, "name": encode("Soggiorno")},
            ]
        )
        self.use(get_properties=[{"code": 0, "value": raw}])
        result = json.loads(bridge.shortcuts())
        self.assertEqual([s["name"] for s in result["shortcuts"]], ["Camere", "Soggiorno"])
        self.assertEqual([s["running"] for s in result["shortcuts"]], [True, False])

    def test_shortcut_details_flatten_the_steps(self):
        raw = json.dumps([[[2, 1, 3, 1, 2], [9, 1, 3, 1, 2]]])
        self.use(action={"code": 0, "out": [{"value": raw}]})
        steps = json.loads(bridge.shortcut_details(32))["steps"]
        self.assertEqual(steps[0], {"target": 2, "suction": 1, "water": 3, "passes": 1, "mode": 2})
        self.assertEqual(len(steps), 2)

    def test_start_shortcut_sends_the_shortcut_status_and_the_id(self):
        cloud = self.use(action={"code": 0})
        result = json.loads(bridge.start_shortcut(32))
        self.assertTrue(result["ok"])
        _, parameters = cloud.sent[0]
        self.assertEqual((parameters["siid"], parameters["aiid"]), (4, 1))
        self.assertEqual(parameters["in"], [{"piid": 1, "value": 25}, {"piid": 10, "value": "32"}])

    def test_pause_and_dock_use_the_verified_actions(self):
        cloud = self.use(action={"code": 0})
        bridge.pause()
        bridge.resume()
        bridge.return_to_dock()
        sent = [(p["siid"], p["aiid"]) for _, p in cloud.sent]
        self.assertEqual(sent, [(2, 2), (2, 1), (3, 1)])

    def test_a_rejected_command_is_reported(self):
        self.use(action={"code": -1})
        result = json.loads(bridge.pause())
        self.assertFalse(result["ok"])
        self.assertEqual(result["error"], "rejected")

    def test_an_exception_becomes_an_error_without_its_text(self):
        def explode(parameters):
            raise RuntimeError("secret detail")

        self.use(get_properties=explode)
        result = json.loads(bridge.status())
        self.assertEqual(result["error"], "failed")
        self.assertNotIn("secret", json.dumps(result))


if __name__ == "__main__":
    unittest.main()
