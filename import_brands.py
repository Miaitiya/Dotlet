"""Offline import of a reviewed metowolf/vCards snapshot. Requires PyYAML."""
import collections
import hashlib
import io
import re
import struct
import sys
import zipfile
from pathlib import Path
import yaml

REV = 'e7ef22a06ddb712de92f00d043385d15c412e1ed'
SHA = 'efed391e95ccbcff03e1c8abe9fb729200fd67acb019926ec9c2309927651422'
ROOT = Path(__file__).resolve().parent / 'assets'
# Only published full numbers. Do not map shared SMS gateways, wildcards or mobile subscribers.
def canonical(number):
    n = re.sub(r'[ ()-]', '', number)
    if n.startswith('+86'):
        n = n[3:]
    if not re.fullmatch(r'\+?[0-9]{5,15}', n):
        return None
    if n.startswith(('106', '00')) or re.fullmatch(r'1[3-9][0-9]{9}', n):
        return None
    return n

def main(source):
    raw = Path(source).read_bytes()
    if hashlib.sha256(raw).hexdigest() != SHA:
        raise ValueError('Unexpected archive. Use https://codeload.github.com/metowolf/vCards/zip/' + REV)
    z = zipfile.ZipFile(io.BytesIO(raw))
    photos, by_number = {}, collections.defaultdict(set)
    for f in sorted(z.namelist()):
        if not f.startswith('vCards-' + REV + '/data/') or not f.endswith('.yaml'):
            continue
        # Read even unquoted numbers as strings so leading zeroes survive.
        basic = yaml.load(z.read(f), Loader=yaml.BaseLoader)['basic']
        name = basic['organization'].strip()
        image = z.read(f[:-5] + '.png')
        if not name or re.search(r'[\t\r\n]', name) or not image.startswith(b'\x89PNG\r\n\x1a\n') or max(struct.unpack('>II',image[16:24])) > 1024:
            raise ValueError(f)
        code = hashlib.sha256(f.split('/data/')[1].encode()).hexdigest()[:16]
        if code in photos:
            raise ValueError(f)
        photos[code] = image
        for entry in basic.get('cellPhone', []):
            n = canonical(entry['number'] if isinstance(entry, dict) else entry)
            if n:
                by_number[n].add((name,code))
    entries = {k: next(iter(v)) for k,v in by_number.items() if len(v)==1}
    if entries['95338'][0]!='顺丰速运' or len(photos)!=327:
        raise ValueError('Invalid snapshot')
    (ROOT/'brands').mkdir(parents=True,exist_ok=True)
    for code, data in photos.items():
        (ROOT/'brands'/(code+'.png')).write_bytes(data)
    (ROOT/'brands.tsv').write_bytes(''.join(n+'\t'+name+'\t'+code+'\n' for n,(name,code) in sorted(entries.items())).encode())
    print(len(photos),'photos,',len(set(entries.values())),'matched cards,',len(entries),'numbers,',len(by_number)-len(entries),'conflicts')

if __name__ == '__main__':
    main(sys.argv[1])
