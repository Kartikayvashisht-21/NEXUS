import unittest
from propose import change
class Checks(unittest.TestCase):
    def test_valid(self): self.assertEqual(change('abc',[dict(old='b',new='z')]),'azc')
    def test_bad(self):
        for a in ['','x','b']:
            with self.assertRaises(ValueError): change('abb',[dict(old=a,new='z')])
    def test_empty(self):
        with self.assertRaises(ValueError): change('abc',[])
unittest.main()
