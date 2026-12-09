#!/usr/bin/env python3
"""Reuse verified branch artifacts from a completed run of this release workflow."""
import argparse
import base64
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import stat
import subprocess
import tempfile
import zipfile

_SPEC = importlib.util.spec_from_file_location('github_release', Path(__file__).with_name('github_release.py'))
gh = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gh)
WORKFLOW = '.github/workflows/build-release.yml'
CHECKS = ('核对固定源码和版本', '校验每个分支的四个成品')


def api(endpoint, *, pages=False):
    args = ['gh', 'api', endpoint]
    if pages:
        args += ['--paginate']
    raw = subprocess.check_output(args, text=True).strip()
    if not pages:
        return json.loads(raw)
    results = []
    decoder = json.JSONDecoder()
    while raw:
        value, end = decoder.raw_decode(raw)
        results.append(value)
        raw = raw[end:].lstrip()
    return results


def plan_reuse(run_id, plan, repo):
    gh.require(re.fullmatch(r'[1-9]\d*', str(run_id)), 'invalid reuse run ID')
    root = f'repos/{repo}'
    run = api(f'{root}/actions/runs/{run_id}')
    gh.require(str(run['id']) == str(run_id) and run['status'] == 'completed', 'reuse run must be completed')
    gh.require(run['repository']['full_name'] == repo and run['head_repository']['full_name'] == repo,
               'reuse run belongs to another repository')
    workflow = api(f'{root}/actions/workflows/build-release.yml')
    gh.require(run['workflow_id'] == workflow['id'] and run['path'] == WORKFLOW,
               'reuse run belongs to another workflow')
    gh.require(run['event'] in ('push', 'workflow_dispatch'), 'untrusted reuse event')
    sha = run['head_sha']
    gh.require(re.fullmatch(r'[0-9a-f]{40}', sha), 'invalid old control SHA')
    content = api(f'{root}/contents/release/github-targets.json?ref={sha}')
    gh.require(content.get('encoding') == 'base64', 'expected a source plan blob')
    old = json.loads(base64.b64decode(content['content']))
    gh.require(old['schema'] == 1 and old['version'] == plan['version'], 'reuse release version differs')
    old_targets = {t['branch']: t for t in old['targets']}
    gh.require(len(old_targets) == len(old['targets']), 'duplicate old branch')
    artifacts = [a for p in api(f'{root}/actions/runs/{run_id}/artifacts?per_page=100', pages=True)
                 for a in p['artifacts']]
    jobs = [j for p in api(f'{root}/actions/runs/{run_id}/jobs?filter=latest&per_page=100', pages=True)
            for j in p['jobs']]
    fresh, reused = [], []
    for target in plan['targets']:
        matches = [a for a in artifacts if a['name'] == 'github-release-' + target['minecraft']]
        if old_targets.get(target['branch']) != target or not matches:
            fresh.append(dict(target, version=plan['version']))
            continue
        gh.require(len(matches) == 1, 'ambiguous old artifact')
        artifact = matches[0]
        gh.require(not artifact['expired'], 'old artifact has expired')
        gh.require(type(artifact['id']) is int and artifact['id'] > 0, 'invalid old artifact ID')
        gh.require(re.fullmatch(r'sha256:[0-9a-f]{64}', artifact.get('digest', '')), 'missing artifact digest')
        completed = [j for j in jobs if j['name'].startswith('build (' + target['branch'] + ', ')
                     and target['ref'] in j['name']]
        gh.require(len(completed) == 1 and completed[0]['conclusion'] == 'success',
                   'old branch build did not succeed at the pinned source')
        for name in CHECKS:
            steps = [s for s in completed[0]['steps'] if s['name'] == name]
            gh.require(len(steps) == 1 and steps[0]['conclusion'] == 'success', 'old source/artifact check did not succeed')
        reused.append({'id': artifact['id'], 'name': artifact['name'], 'digest': artifact['digest'],
                       'job_id': completed[0]['id'], 'target': target})
    return {'matrix': {'include': fresh},
            'reuse': {'repository': repo, 'run_id': str(run_id), 'source_control_sha': sha,
                      'version': plan['version'], 'artifacts': reused}}


def download(repo, artifact_id, destination):
    with Path(destination).open('wb') as stream:
        subprocess.run(['gh', 'api', f'repos/{repo}/actions/artifacts/{artifact_id}/zip'],
                       stdout=stream, check=True)


def restore(report, directory, plan, repo):
    gh.require(report['repository'] == repo and report['version'] == plan['version'], 'wrong reuse repository/version')
    gh.require(re.fullmatch(r'[1-9]\d*', report['run_id']) and
               re.fullmatch(r'[0-9a-f]{40}', report['source_control_sha']), 'invalid reuse provenance')
    entries = report['artifacts']
    gh.require(len({e['id'] for e in entries}) == len(entries) and
               len({e['target']['branch'] for e in entries}) == len(entries), 'duplicate reused artifact or branch')
    directory = Path(directory)
    directory.mkdir(parents=True, exist_ok=True)
    restored = []
    for entry in entries:
        target = next((t for t in plan['targets'] if t['branch'] == entry['target']['branch']), None)
        gh.require(target is not None and target == entry['target'], 'reused source or metadata differs from current plan')
        gh.require(type(entry['id']) is int and entry['id'] > 0 and
                   entry['name'] == 'github-release-' + target['minecraft'] and
                   re.fullmatch(r'sha256:[0-9a-f]{64}', entry['digest']), 'invalid reused artifact')
        with tempfile.TemporaryDirectory(prefix='lumen-reuse-') as temporary:
            temporary = Path(temporary)
            archive = temporary / 'artifact.zip'
            download(repo, entry['id'], archive)
            with archive.open('rb') as stream:
                digest = 'sha256:' + hashlib.file_digest(stream, 'sha256').hexdigest()
            gh.require(digest == entry['digest'], 'old artifact ZIP digest differs')
            staging = temporary / 'staged'
            staging.mkdir()
            expected = set(gh.filenames(plan, target).values())
            with zipfile.ZipFile(archive) as z:
                infos = z.infolist()
                gh.require(len(infos) == len(expected) and {i.filename for i in infos} == expected,
                           'old artifact must contain exactly four expected JARs without paths')
                for info in infos:
                    gh.require(not stat.S_ISLNK(info.external_attr >> 16), 'symlink in old artifact')
                    with z.open(info) as src, (staging / info.filename).open('wb') as dst:
                        shutil.copyfileobj(src, dst)
            rows = gh.validate(staging, plan, target['branch'])
            gh.require(not any((directory / name).exists() or (directory / name).is_symlink() for name in expected), 'reused artifact would overwrite another JAR')
            for name in expected:
                shutil.copyfile(staging / name, directory / name)
            restored.append({'artifact_id': entry['id'], 'zip_digest': digest, 'files': rows})
    return {'provenance': report, 'restored': restored}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=('plan', 'restore'))
    parser.add_argument('path', help='run ID for plan; JSON reuse report for restore')
    parser.add_argument('directory', nargs='?')
    parser.add_argument('--repo', default=os.environ.get('GITHUB_REPOSITORY', 'MOPELotus/ModernUI-MC-Lumen'))
    args = parser.parse_args()
    gh.require(re.fullmatch(r'[\w.-]+/[\w.-]+', args.repo), 'invalid repository')
    plan = gh.load_plan()
    if args.command == 'plan':
        result = plan_reuse(args.path, plan, args.repo)
    else:
        gh.require(args.directory is not None, 'restore needs a bundle directory')
        result = restore(json.loads(Path(args.path).read_text()), args.directory, plan, args.repo)
    print(json.dumps(result, separators=(',', ':')))


if __name__ == '__main__':
    main()
