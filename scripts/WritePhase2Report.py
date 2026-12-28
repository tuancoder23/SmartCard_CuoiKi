"""Generate reviewable evidence from real JUnit XML, OpenAPI and the built JAR."""
from pathlib import Path
import datetime
import hashlib
import json
import subprocess
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]

def suites(directory):
    rows = []
    for path in sorted(directory.glob('TEST-*.xml')):
        suite = ET.parse(path).getroot()
        rows.append((path, suite))
    if not rows:
        raise SystemExit(f'No JUnit XML in {directory}; run tests first')
    return rows

backend = suites(ROOT / 'backend/target/surefire-reports')
phase1 = suites(ROOT / 'target/surefire-reports')

def totals(rows):
    tests = sum(int(s.get('tests', '0')) for _, s in rows)
    failures = sum(int(s.get('failures', '0')) + int(s.get('errors', '0')) for _, s in rows)
    skipped = sum(int(s.get('skipped', '0')) for _, s in rows)
    return tests, tests - failures - skipped, failures, skipped

b = totals(backend)
p = totals(phase1)
jar = ROOT / 'backend/target/equipment-backend-0.2.0-SNAPSHOT.jar'
with zipfile.ZipFile(jar) as archive:
    bad = [name for name in archive.namelist() if 'jcardsim' in name.lower() or name.startswith(('BOOT-INF/classes/javacard/', 'BOOT-INF/classes/vn/edu/smartcard/EquipmentCard', 'BOOT-INF/classes/vn/edu/smartcard/host/'))]
    if bad:
        raise SystemExit('Simulator/Applet/Host classes found in production artifact')
digest = hashlib.sha256(jar.read_bytes()).hexdigest().upper()
lines = ['# Bằng chứng kiểm thử Giai đoạn 2', '', f"Tổng hợp {datetime.datetime.now(datetime.timezone.utc).isoformat()} từ JUnit XML thật. Không tạo test SKIP giả.", '', '| Phạm vi | Tổng | PASS | FAIL/ERROR | SKIP |', '|---|---:|---:|---:|---:|', f'| Backend | {b[0]} | {b[1]} | {b[2]} | {b[3]} |', f'| Regression Giai đoạn 1 | {p[0]} | {p[1]} | {p[2]} | {p[3]} |', '', '## Nhóm backend', '', '| Nhóm | Loại | Tổng | PASS | FAIL/ERROR | SKIP |', '|---|---|---:|---:|---:|---:|']
for _, suite in backend:
    count, passed, failed, skipped = totals([(None, suite)])
    kind = 'Unit / JCA, binary contract, fee rounding' if suite.get('name', '').endswith('ProtocolUnitTest') else 'Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu'
    lines.append(f"| {suite.get('name')} | {kind} | {count} | {passed} | {failed} | {skipped} |")
lines += ['', '## Từng ca backend', '', '| Nhóm | Ca kiểm thử | Kết quả |', '|---|---|---|']
for _, suite in backend:
    for case in suite.findall('testcase'):
        result = 'FAIL' if case.find('failure') is not None or case.find('error') is not None else ('SKIP' if case.find('skipped') is not None else 'PASS')
        name = case.get('name', '').replace('|', '/')
        lines.append(f"| {suite.get('name')} | {name} | {result} |")
lines += ['', '## Artifact', '', f'- JAR: `backend/target/{jar.name}` ({jar.stat().st_size} byte).', f'- SHA256: `{digest}`.', '- Đã kiểm tra production JAR không có jCardSim hoặc source Applet/Host ở BOOT-INF/classes.', '- Nguồn kiểm thử: `backend/target/surefire-reports/TEST-*.xml` và `target/surefire-reports/TEST-*.xml`.']
evidence_file = ROOT / '.tools/backend-http-evidence.json'
if evidence_file.exists():
    evidence = json.loads(evidence_file.read_text(encoding='utf-8-sig'))
    lines += ['', '## Kiểm tra JAR chạy HTTP thật', '', '```json', json.dumps(evidence, ensure_ascii=False, indent=2), '```']
api_path = ROOT / 'docs/OPENAPI_PHASE2.json'
if api_path.exists():
    api = json.loads(api_path.read_text(encoding='utf-8-sig'))
    operations = [(method.upper(), path) for path, item in api['paths'].items() for method in item if method in {'get', 'post', 'put', 'delete', 'patch'}]
    lines += ['', f'## {len(operations)} API operations từ OpenAPI', '', '| Method | Path | Quyền |', '|---|---|---|']
    for method, path in sorted(operations, key=lambda x: (x[1], x[0])):
        role = 'Public' if path in {'/api/v1/admin/auth/login', '/api/v1/card/auth/challenge', '/api/v1/card/auth/verify'} else ('ADMIN' if '/admin/' in path else ('USER' if '/user/' in path else 'Authenticated'))
        lines.append(f'| {method} | `{path}` | {role} |')
out = ROOT / 'docs/PHASE2_RESULTS_GENERATED.md'
out.write_text('\n'.join(lines) + '\n', encoding='utf-8')
manifest = ROOT / 'docs/PHASE2_FILE_MANIFEST.md'
manifest.touch(exist_ok=True)
new = subprocess.check_output(['git', '-C', str(ROOT), 'ls-files', '--others', '--exclude-standard'], text=True, encoding='utf-8').splitlines()
modified = subprocess.check_output(['git', '-C', str(ROOT), 'diff', '--name-only'], text=True, encoding='utf-8').splitlines()
protected = [name for name in modified if name.startswith(('smartcard-applet/', 'host-tests/')) or name in {'pom.xml', 'scripts/BuildCap.ps1', 'RTK.md', 'AGENTS.md'}]
if protected:
    raise SystemExit(f'Unexpected changes in protected Phase 1 files: {protected}')
manifest.write_text('# File bàn giao Giai đoạn 2\n\n## File mới\n\n' + '\n'.join(f'- `{name}`' for name in new) + '\n\n## File có sẵn đã sửa\n\n' + '\n'.join(f'- `{name}`' for name in modified) + '\n\nPOM/root Applet/Host source và BuildCap/RTK không thay đổi. `.tools`, target, credential và `.env` không thuộc bàn giao Git.\n', encoding='utf-8')
print(f'Backend PASS={b[1]}, FAIL/ERROR={b[2]}, SKIP={b[3]}; Phase1 PASS={p[1]}, FAIL/ERROR={p[2]}, SKIP={p[3]}')
print(f'JAR SHA256={digest}; new files={len(new)}; modified existing files={len(modified)}')
if b[2] or p[2]:
    raise SystemExit('There are failing tests; see generated report')
