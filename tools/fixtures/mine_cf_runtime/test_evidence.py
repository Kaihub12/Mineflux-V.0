import unittest
from verify_evidence import validate_marker
class Evidence(unittest.TestCase):
  def setUp(self):
    self.h='MINEFLUX_CF_DEDICATED_OK assertions=750000'
    self.rows=[f'mine={i} ore={s} quick=6 lower={27 if i==6 else 25} peer={25 if i==6 else 27} return={29 if i==6 else 34} worstUseful={30 if i==6 else 33} useful={59 if i==6 else 71} totalReviewed={61 if i==6 else 73}' for i in (6,7) for s in ('full','half','empty','regen')]
  def validate(self,rows):validate_marker('\n'.join([self.h]+rows))
  def test_valid(self):self.validate(self.rows)
  def test_missing(self):
    for n in range(8):
      with self.assertRaises(ValueError):self.validate(self.rows[:n]+self.rows[n+1:])
  def test_duplicate(self):
    for n in range(8):
      r=self.rows[:];r[n]=r[(n+1)%8]
      with self.assertRaisesRegex(ValueError,'duplicated'):self.validate(r)
  def test_foreign_identifiers(self):
    for i in ('3','4','8'):
      with self.assertRaises(ValueError):self.validate([self.rows[0].replace('mine=6','mine='+i)]+self.rows[1:])
  def test_wrong_floor_count(self):
    with self.assertRaisesRegex(ValueError,'wrong deck'):self.validate([self.rows[0].replace('totalReviewed=61','totalReviewed=63')]+self.rows[1:])
  def test_route_drift(self):
    with self.assertRaisesRegex(ValueError,'frozen route distances'):self.validate([self.rows[0].replace('lower=27','lower=28')]+self.rows[1:])
  def test_append_corruption(self):
    with self.assertRaises(ValueError):self.validate(self.rows[:-1]+[self.rows[-1]+' duplicated'])
if __name__=='__main__':unittest.main()
