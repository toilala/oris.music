#!/usr/bin/env python3
"""Runs the JVM unit tests that prove rules which cannot be forced on an emulator, and reports
their real result: a rule that only compiles proves nothing."""
import glob
import subprocess
import xml.etree.ElementTree as ET

TASK = ':app:testFossDebugUnitTest'
FILTER = '*BoundaryStallTest*'

r = subprocess.run(['./gradlew', TASK, '--tests', FILTER, '--console=plain'], capture_output=True)
out = (r.stdout + r.stderr).decode('utf-8', 'replace')
print(out[-4000:], flush=True)
if r.returncode:
    raise AssertionError('the boundary rule tests failed')
reports = glob.glob('app/build/test-results/testFossDebugUnitTest/*.xml')
if not reports:
    raise AssertionError('the unit test task produced no report')
tests = 0
failures = 0
for path in reports:
    root = ET.parse(path).getroot()
    tests += int(root.get('tests', 0) or 0)
    failures += int(root.get('failures', 0) or 0) + int(root.get('errors', 0) or 0)
print('UNIT tests=%d failures=%d' % (tests, failures), flush=True)
if tests < 4 or failures:
    raise AssertionError('expected four boundary rule tests to pass, got %d tests and %d failures' % (tests, failures))
print('PASS: boundary rule unit tested', flush=True)
