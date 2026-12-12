"""Exercise the actual course compiler without modifying the checked-in pack."""
from pathlib import Path
import runpy
import sys
import unittest
from unittest.mock import patch

compiler = Path(__file__).with_name('check.py')


class PackChecks(unittest.TestCase):
    def reject(self, filename, original, replacement):
        read = Path.read_text
        def fixture(path, **kwargs):
            source = read(path, **kwargs)
            if path.name != filename:
                return source
            if original not in source:
                raise RuntimeError(f'Stale test fixture for {filename}')
            return source.replace(original, replacement, 1)
        with patch.object(Path, 'read_text', fixture), patch.object(sys, 'argv', [str(compiler)]):
            with self.assertRaises(AssertionError) as problem:
                runpy.run_path(str(compiler))
            self.assertNotIn('Run python tools/check.py', str(problem.exception))

    def test_blank_translations(self):
        self.reject('units.txt','Greetings|Begrüßung','Greetings|  ')
        self.reject('vocabulary.txt','Gün/day/Tag','Gün/ /Tag')

    def test_dangling_words(self):
        self.reject('units.txt','Merhaba!', 'Xmissing!')
        self.reject('units.txt','kim+sin', 'absent+sin')

    def test_colliding_translations(self):
        self.reject('vocabulary.txt','sonra/then or afterwards','sonra/never')

    def test_bad_evidence_or_alignment(self):
        self.reject('comprehension.txt','1|2|The speaker is Ece.', '1|99|The speaker is Ece.')
        self.reject('units.txt','Good morning!', 'Good morning')

    def test_stable_progress_indices(self):
        self.reject('progress-v1.json','Ben Ece.', 'Ben Ali.')

    def test_grammar_parts(self):
        self.reject('grammar.txt','tea+question','tea')

    def test_reject_stale_asset(self):
        read = Path.read_text
        def stale(path, **kwargs):
            return '{}' if path.name == 'tr.json' else read(path, **kwargs)
        with patch.object(Path, 'read_text', stale), patch.object(sys, 'argv', [str(compiler)]):
            with self.assertRaisesRegex(AssertionError, 'Run python tools/check.py'):
                runpy.run_path(str(compiler))
