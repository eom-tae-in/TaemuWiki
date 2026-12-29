"""12장과 13장: 거르기, 순위, 인용, 보류, 낡은 색인이에요."""
import unittest
from datetime import datetime

from garam import domain, fixtures
from garam.context import demo_context
from garam.events import EventLog
from garam.rag import (Vectors, citation_ok, cosine, eligible, fee_from_docs, load_chunks,
                       parse_doc, rrf, search)

Q = "60분권으로 75분을 타면 한 사람당 초과요금은 얼마야?"


class Rag(unittest.TestCase):
    def setUp(self):
        self.ctx, self.chunks, self.vectors = demo_context(), load_chunks(), Vectors()
        self.log = EventLog(self.ctx)

    def fee(self, chunks=None, ctx=None, mode="hybrid", k=3):
        return fee_from_docs(Q, ctx or self.ctx, 75, chunks or self.chunks, self.log,
                             mode, k, self.vectors)

    def test_similar_but_expired_wins_without_filter(self):
        for mode in ("bm25", "dense", "hybrid"):
            top = search(Q, self.chunks, mode, 1, self.vectors)[0][0]
            self.assertEqual(top["doc_id"], "A-v1")

    def test_filter_then_answer_with_citation(self):
        r = self.fee()
        self.assertEqual((r["extra_fee_per_person_krw"], r["policy_id"]), (400, "A-v2"))
        self.assertTrue(citation_ok(r["citation"], self.chunks, "CITY_A", self.ctx.clock()))
        used = {i.split("#")[0] for i in self.log.of("retrieved")[0]["chunk_ids"]}
        self.assertEqual(used, {"A-v2"})

    def test_missing_source_abstains(self):
        only_old = [c for c in self.chunks if c["doc_id"] != "A-v2"]
        self.assertEqual(self.fee(only_old)["reason"], "no_evidence")

    def test_conflicting_sources_abstain(self):
        twin = parse_doc((fixtures.DATA_DIR / "policy_docs/A-v2.md").read_text("utf-8")
                         .replace("200원", "300원").replace("doc_id: A-v2", "doc_id: A-v2b"))
        self.assertEqual(self.fee(self.chunks + twin, mode="bm25", k=9)["status"], "abstained")

    def test_time_and_region_change_the_source(self):
        old = demo_context(now=datetime.fromisoformat("2026-04-30T23:59:59+09:00"))
        self.assertEqual(self.fee(ctx=old)["extra_fee_per_person_krw"], 200)
        self.assertEqual(self.fee(ctx=demo_context("CITY_B"))["extra_fee_per_person_krw"], 1000)
        self.assertEqual(self.fee(ctx=demo_context("CITY_C"))["status"], "abstained")

    def test_forged_citations_fail(self):
        good, at = self.fee()["citation"], self.ctx.clock()
        for bad in ({"quote": "시작한 10분마다 20원"}, {"chunk_id": "A-v1#초과요금"},
                    {"chunk_id": "없는 조각"}, {"sha256": "0" * 64}):
            self.assertFalse(citation_ok({**good, **bad}, self.chunks, "CITY_A", at))

    def test_stale_index_is_detected(self):
        for change in ({"sha256": "바뀐 원문"}, {"chunk_id": "새 조각"}):
            with self.assertRaises(domain.Unavailable):
                self.vectors.score(Q, {**self.chunks[0], **change})

    def test_rrf_and_cosine(self):
        self.assertEqual(rrf([["a", "b"], ["b", "c"]]), ["b", "a", "c"])
        self.assertAlmostEqual(cosine((0.6, 0.8), (0.8, 0.6)), 0.96)
        self.assertTrue(all(eligible(c, "CITY_A", self.ctx.clock()) == (c["doc_id"] == "A-v2")
                            for c in self.chunks))


if __name__ == "__main__":
    unittest.main()
