"""22장: 평가 세트와 채점기가 제대로 가려내는지 확인해요."""
import json
import unittest

from evals.run_eval import (agent, baseline, grade, load_cases, memorized, run_suite, wilson)
from garam import models
from garam.context import demo_context
from steps import step22_judge, step22_measure


def failed_ids(rows):
    return {c["id"] for c, _, wrong in rows if wrong}


class EvalSuiteTest(unittest.TestCase):
    def test_required_situations_are_all_present(self):
        text = " ".join(c["situation"] for c in load_cases())
        for word in ["정상", "기준 시각 경계", "거리 경계", "동률", "다른 지역", "유효기간이 끝난",
                     "정책 조회 실패", "재고 조회 실패", "빈 결과", "잘못된 도구 인자", "반복 호출",
                     "무관한 지시", "미승인 쓰기", "재전송", "응답 중단", "바꿔 말하기", "관측값 변경"]:
            self.assertIn(word, text)

    def test_agent_passes_data_and_fault_cases(self):
        rows = run_suite(agent(models.happy_model), ("data", "fault"))
        self.assertEqual(set(), failed_ids(rows))

    def test_baseline_fails_only_the_paraphrase(self):
        self.assertEqual({"E15"}, failed_ids(run_suite(baseline, ("data", "question"))))

    def test_memorized_answer_is_caught(self):
        failed = failed_ids(run_suite(memorized, ("data", "question")))
        self.assertNotIn("E01", failed)          # 정상 질문만 보면 완벽해 보여요
        self.assertGreaterEqual(len(failed), 8)  # 조건을 바꾸면 들통나요

    def test_expected_answers_never_reach_the_model(self):
        seen = []

        class Spy:
            def complete(self, messages, tools):
                seen.append(json.dumps([messages, tools], ensure_ascii=False))
                return models.ModelReply("{}")

        run_suite(agent(Spy), ("data", "question"))
        for text in seen:
            self.assertNotIn("expect", text)
            self.assertNotIn("S03", text)
            self.assertNotIn("A-v2", text)

    def test_leak_is_reported_even_if_the_answer_is_right(self):
        seen = {"station_id": "S03", "_text": "B01 강변 8대"}
        self.assertEqual(["유출: B01"], grade({"station_id": "S03", "absent": ["B01"]}, seen))

    def test_wilson_interval_is_wide_for_small_samples(self):
        low, high = wilson(10, 10)
        self.assertAlmostEqual(0.722, low, places=3)
        self.assertEqual(1.0, high)
        self.assertGreater(wilson(100, 100)[0], 0.96)

    def test_judge_that_only_looks_at_position_is_exposed(self):
        rows = step22_judge.judge(step22_judge.PrefersFirst())
        self.assertTrue(all(front for *_, front, _ in rows))    # 한 순서로만 물으면 만점이에요
        self.assertFalse(any(front and back for *_, front, back in rows))

    def test_paired_and_agreement_numbers(self):
        self.assertAlmostEqual(step22_measure.sign_test(5, 1), 14 / 64)
        self.assertEqual(step22_measure.kappa([("a", "a"), ("b", "b")])[1], 1.0)
        self.assertAlmostEqual(step22_measure.kappa([("a", "a"), ("a", "b"),
                                                     ("b", "a"), ("b", "b")])[1], 0.0)


if __name__ == "__main__":
    unittest.main()
