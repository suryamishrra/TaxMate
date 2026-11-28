"""Independent FY 2025-26 ordinary-income surcharge worksheet; no TaxMate imports.

For threshold T, slab tax B, previous/new surcharge rates p/q and excess d,
normal tax+surcharge=(B+0.3d)(1+q); relief cap=B(1+p)+d.
Their intersection is d=B(q-p)/(0.7-0.3q). Income values are ₹10 multiples.
Run: python3 scripts/derive_surcharge_fixtures.py
"""
from decimal import Decimal as D, ROUND_FLOOR
import json
from pathlib import Path

CASES = [
    ('OLD', 5000000, '1312500', '0', '.10'),
    ('OLD', 10000000, '2812500', '.10', '.15'),
    ('OLD', 20000000, '5812500', '.15', '.25'),
    ('OLD', 50000000, '14812500', '.25', '.37'),
    ('NEW', 5000000, '1080000', '0', '.10'),
    ('NEW', 10000000, '2580000', '.10', '.15'),
    ('NEW', 20000000, '5580000', '.15', '.25'),
]
def text(x): return format(x.normalize(), 'f') if x else '0'
def ten(x): return ((x.to_integral_value(rounding=ROUND_FLOOR)+D(5))//D(10))*D(10)
fixtures=[]
for regime, threshold, b, previous, current in CASES:
    base, p, q = D(b), D(previous), D(current)
    end = base*(q-p)/(D('.7')-D('.3')*q)
    floor = int((end/D(10)).to_integral_value(rounding=ROUND_FLOOR))*10
    ceil = floor if D(floor)==end else floor+10
    points=[('below',-10),('at',0),('above',10),('within',(floor//20)*10),('pre-end',floor-10),('last-grid',floor),('post-end',ceil+10 if ceil==floor else ceil)]
    for label, excess in points:
        slab=base+D('.3')*D(excess)
        raw=slab*(p if excess<=0 else q)
        cap=base*(1+p)+D(excess)
        actual=min(slab+raw,cap) if excess>0 else slab+raw
        surcharge=actual-slab
        relief=raw-surcharge
        cess=actual*D('.04')
        fixtures.append(dict(id=f'{regime}-{threshold}-{label}',regime=regime,threshold=threshold,income=threshold+excess,cessation_excess=text(end),slab=text(slab),rebate='0',surcharge=text(surcharge),surchargeRelief=text(relief),cess=text(cess),liability=text(ten(actual+cess))))
path=Path('src/test/resources/surcharge-boundaries.json')
path.write_text(json.dumps(fixtures,indent=2)+'\n')
print(f'{len(fixtures)} fixtures written to {path}')
