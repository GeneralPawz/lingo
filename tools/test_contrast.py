"""Check text and surface pairs used by the app and both feedback states."""
import unittest
from pathlib import Path

def luminance(rgb):
    channels = [v / 255 for v in bytes.fromhex(rgb)]
    linear = [v / 12.92 if v <= .04045 else ((v+.055)/1.055)**2.4 for v in channels]
    return sum(a*b for a,b in zip(linear,(.2126,.7152,.0722)))

def contrast(pair):
    low, high = sorted(map(luminance,pair))
    return (high+.05)/(low+.05)

pairs = [
    ('172d29','f8f6ef'), ('006857','ffffff'), ('006857','f8f6ef'),
    ('004638','c7efe2'), ('83dbc7','1a2927'), ('83dbc7','101e1c'),
    ('ffffff','07584d'), ('ffd18a','07584d'), ('bcf5dc','07584d'),
    ('ffd18a','003e37'), ('bcf5dc','003e37'), ('073f29','bcf5dc'),
    ('073f29','97efbb'), ('802018','ffd6cf'), ('ffffff','07623f'),
    ('ffffff','922f24'), ('ffffff','006457'), ('20394a','fffaf0'),
]

class ContrastChecks(unittest.TestCase):
    def test_text_on_surface(self):
        root = Path(__file__).resolve().parents[1] / 'app/src/main/java'
        colors = ''.join(path.read_text(encoding="utf8") for path in root.rglob('*.kt')).lower()
        for pair in pairs:
            with self.subTest(colors=pair):
                for color in pair:
                    if color != 'ffffff':
                        self.assertIn("0xff"+color, colors)
                self.assertGreaterEqual(contrast(pair),4.5)
