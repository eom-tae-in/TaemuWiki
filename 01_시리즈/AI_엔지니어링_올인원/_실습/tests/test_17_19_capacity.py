"""17~19장: 손으로 계산한 값과 코드가 같은지 봐요."""
import unittest

from steps import step17_blocks as blocks
from steps import step17_kv_memory as kv
from steps import step18_batching as batch
from steps import step19_capacity as cap


class CapacityTest(unittest.TestCase):
    def test_example_model_is_512_mib(self):
        self.assertEqual(kv.kv_bytes(32, 8, 128, 4096), 512 * kv.MIB)

    def test_engine_log_matches_block_math(self):
        per_block = kv.kv_bytes(28, 8, 128, 64)
        self.assertEqual(2 * kv.GIB // per_block * 64, 18_688)

    def test_only_full_blocks_with_same_front_are_reused(self):
        cache = blocks.PrefixCache()
        cache.run("a" * 20)
        self.assertEqual(cache.run("a" * 20), (16, 4))
        self.assertEqual(cache.run("b" + "a" * 19), (0, 20))
        self.assertEqual(cache.run("a" * 20, salt="tenant-b"), (0, 20))

    def test_continuous_batching_finishes_every_job(self):
        jobs = [3, 20, 4, 5]
        self.assertEqual(batch.static(jobs, 2), [3, 20, 24, 25])
        self.assertEqual(batch.continuous(jobs, 2), [3, 20, 7, 12])

    def test_speculation_formula(self):
        self.assertAlmostEqual(batch.accepted(0.0, 4), 1.0)
        self.assertAlmostEqual(batch.accepted(1.0, 4), 5.0)
        self.assertAlmostEqual(batch.accepted(0.7, 4), batch.simulate(0.7, 4), places=1)

    def test_replicas_and_hpa(self):
        self.assertEqual(cap.replicas(4, 2.0, 8), (8.0, 2))
        self.assertEqual([cap.hpa(3, m, 4) for m in (4.3, 9, 1)], [3, 7, 1])

    def test_slow_start_grows_the_queue(self):
        self.assertEqual(cap.surge(9, 4, 1, 2, 136)[0], 5 * 136)


if __name__ == "__main__":
    unittest.main()
