import unittest
from avaliar import metrics,load
from tempfile import TemporaryDirectory
from pathlib import Path

class MetricsTest(unittest.TestCase):
    def test_exact(self):
        a={"a":[200,160,120,80,40]}
        self.assertEqual(metrics(a,a)["mae_total"],0)
    def test_bias_and_competencies(self):
        r=metrics({"a":[120]*5},{"a":[160,80,120,120,120]})
        self.assertEqual(r["mae_total"],0)
        self.assertEqual(r["mae_competencias"],[40,40,0,0,0])
        self.assertEqual(r["acerto_exato_competencias"],.6)
    def test_missing(self):
        with self.assertRaises(ValueError): metrics({"a":[0]*5},{})
    def test_invalid(self):
        with TemporaryDirectory() as d:
            p=Path(d)/"a.jsonl"
            p.write_text('{"id":"a","notas":[1,0,0,0,0]}')
            with self.assertRaises(ValueError): load(p)
