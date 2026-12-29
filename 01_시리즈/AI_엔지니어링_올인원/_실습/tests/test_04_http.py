"""4장: 나눠 띄운 Core와 Agent 사이의 계약을 확인해요."""
import contextlib
import io
import unittest

from garam import fixtures
from garam.http_api import Agent, Core
from steps.step04_split import post, start


class SplitTest(unittest.TestCase):
    def setUp(self):
        self.out = io.StringIO()
        redirect = contextlib.redirect_stdout(self.out)
        redirect.__enter__()
        self.addCleanup(redirect.__exit__, None, None, None)

    def up(self, app):
        server, url = start(app)
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        return url

    def ask(self, body=None, token="demo-a", agent=None, **core):
        url = self.up(Core(agent or self.up(Agent()), **core))
        return post(url + "/questions", body or {"question": fixtures.QUESTION}, token)

    def test_same_answer_as_one_process(self):
        status, body = self.ask()
        self.assertEqual((200, "S03", 400), (status, body["station"]["station_id"],
                                             body["fee"]["extra_fee_per_person_krw"]))

    def test_request_id_reaches_the_agent_log(self):
        _, body = self.ask()
        self.assertIn(body["request_id"], self.out.getvalue())

    def test_region_comes_from_login_not_from_body(self):
        _, body = self.ask({"question": fixtures.QUESTION, "region": "CITY_B"})
        self.assertEqual("S03", body["station"]["station_id"])

    def test_errors_keep_their_own_status(self):
        self.assertEqual(401, self.ask(token=None)[0])
        self.assertEqual(400, self.ask({"question": 3})[0])
        self.assertEqual(503, self.ask(agent="http://127.0.0.1:9")[0])
        self.assertEqual(504, self.ask(agent=self.up(Agent(delay=0.3)), timeout=0.05)[0])

    def test_agent_refuses_callers_other_than_core(self):
        url = self.up(Agent())
        status, _ = post(url + "/runs", {"question": "q", "user_id": "x", "region": "CITY_B"})
        self.assertEqual(403, status)

    def test_inner_error_is_not_shown_to_the_user(self):
        def broken():
            raise RuntimeError("비밀 주소 10.0.0.7")
        status, body = self.ask(agent=self.up(Agent(broken)))
        self.assertEqual(502, status)
        self.assertNotIn("10.0.0.7", str(body))


if __name__ == "__main__":
    unittest.main()
