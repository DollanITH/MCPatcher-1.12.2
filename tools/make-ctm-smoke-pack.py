"""Generate an original, diagnostic 47-tile pack (no upstream assets copied)."""
import json
from pathlib import Path
import struct
import zlib
import zipfile

root = Path(__file__).resolve().parents[1]
target = root / 'run' / 'resourcepacks' / 'mcpatcher-ctm-smoke.zip'
target.parent.mkdir(parents=True, exist_ok=True)

def chunk(kind, data):
    return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff)

def tile(index):
    rows = bytearray()
    for y in range(16):
        rows.append(0)
        for x in range(16):
            border = x in (0, 15) or y in (0, 15)
            rows.extend((255, 255, 255, 255) if border else ((index * 53) % 256, (index * 97) % 256, (index * 149) % 256, 200))
    return b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 16, 16, 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(bytes(rows))) + chunk(b'IEND', b'')

with zipfile.ZipFile(target, 'w', compression=zipfile.ZIP_DEFLATED) as out:
    out.writestr('pack.mcmeta', json.dumps({'pack': {'pack_format': 3, 'description': 'MCPatcher diagnostic CTM tiles (not production art)'}}))
    base = 'assets/minecraft/mcpatcher/ctm/smoke/'
    out.writestr(base + 'glass.properties', 'matchBlocks=minecraft:glass\nmethod=ctm\ntiles=0-46\nconnect=block\n')
    for i in range(47):
        out.writestr(base + str(i) + '.png', tile(i))
print(target)
