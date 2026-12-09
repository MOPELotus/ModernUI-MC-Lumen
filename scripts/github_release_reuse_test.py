#!/usr/bin/env python3
"""Offline source-provenance and archive-boundary checks for release artifact reuse."""
import base64
import copy
import hashlib
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest import mock
import zipfile

ROOT = Path(__file__).parent


def module(name, filename):
    spec = importlib.util.spec_from_file_location(name, ROOT / filename)
    result = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(result)
    return result


reuse = module('release_reuse', 'github_release_reuse.py')
fixtures = module('release_fixtures', 'github_release_test.py')
PLAN = reuse.gh.load_plan()
REPO = 'MOPELotus/ModernUI-MC-Lumen'


class ReuseGuards(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.old = copy.deepcopy(PLAN)
        next(t for t in self.old['targets'] if t['branch'] == '26.1')['ref'] = '0' * 40
        self.run = {'id': 77, 'status': 'completed', 'workflow_id': 5, 'path': reuse.WORKFLOW,
                    'repository': {'full_name': REPO}, 'head_repository': {'full_name': REPO},
                    'head_sha': 'f' * 40, 'event': 'workflow_dispatch'}
        self.artifacts = []
        self.jobs = []
        for index, target in enumerate(self.old['targets']):
            if target['branch'] == 'master':
                continue
            self.artifacts.append({'id': index + 1, 'name': 'github-release-' + target['minecraft'],
                                   'digest': 'sha256:' + 'a' * 64, 'expired': False})
            self.jobs.append({'id': index + 100, 'name': 'build (' + target['branch'] + ', ' + target['ref'] + ', ...)',
                              'conclusion': 'success', 'steps': [{'name': name, 'conclusion': 'success'}
                                                                for name in reuse.CHECKS]})

    def api(self, endpoint, *, pages=False):
        if endpoint.endswith('/runs/77'):
            return self.run
        if endpoint.endswith('/workflows/build-release.yml'):
            return {'id': 5}
        if '/contents/' in endpoint:
            return {'encoding': 'base64', 'content': base64.b64encode(json.dumps(self.old).encode()).decode()}
        if '/artifacts?' in endpoint:
            return [{'artifacts': self.artifacts}]
        if '/jobs?' in endpoint:
            return [{'jobs': self.jobs}]
        self.fail('Unexpected API request: ' + endpoint)

    def planning(self):
        with mock.patch.object(reuse, 'api', side_effect=self.api):
            return reuse.plan_reuse('77', PLAN, REPO)

    def test_paginated_api_supports_consecutive_json_without_slurp(self):
        with mock.patch.object(reuse.subprocess, 'check_output', return_value='{"artifacts": []}\n{"artifacts": [{"id": 1}]}') as command:
            self.assertEqual(reuse.api('endpoint', pages=True), [{'artifacts': []}, {'artifacts': [{'id': 1}]}])
            self.assertNotIn('--slurp', command.call_args.args[0])

    def test_seven_unchanged_targets_reused_and_only_two_rebuilt(self):
        result = self.planning()
        self.assertEqual({t['branch'] for t in result['matrix']['include']}, {'26.1', 'master'})
        self.assertEqual(len(result['reuse']['artifacts']), 7)
        for row in result['reuse']['artifacts']:
            self.assertIn(row['target'], PLAN['targets'])

    def test_reject_other_repository_workflow_version_or_unfinished_run(self):
        for field, value in [('head_repository', {'full_name': 'attacker/fork'}),
                             ('workflow_id', 8), ('status', 'in_progress'), ('event', 'pull_request')]:
            with self.subTest(field=field):
                with mock.patch.dict(self.run, {field: value}):
                    with self.assertRaises(ValueError): self.planning()
        self.old['version'] = '3.13.0.13'
        with self.assertRaisesRegex(ValueError, 'version differs'): self.planning()

    def test_missing_failed_or_different_source_checks_refuse_reuse(self):
        target_job = self.jobs[0]
        for changes in [{'conclusion': 'failure'}, {'steps': []},
                        {'steps': [{'name': name, 'conclusion': 'skipped'} for name in reuse.CHECKS]},
                        {'name': 'build (1.21.1, ' + 'b' * 40 + ', ...)'}]:
            with self.subTest(changes=changes), mock.patch.dict(target_job, changes):
                with self.assertRaises(ValueError): self.planning()

    def test_ambiguous_expired_or_digestless_artifact_refused(self):
        self.artifacts.append(dict(self.artifacts[0], id=90))
        with self.assertRaisesRegex(ValueError, 'ambiguous'): self.planning()
        self.artifacts.pop()
        for changes in [{'expired': True}, {'digest': 'sha256:bad'}]:
            with self.subTest(changes=changes), mock.patch.dict(self.artifacts[0], changes):
                with self.assertRaises(ValueError): self.planning()

    def archive_and_report(self):
        target = PLAN['targets'][0]
        staging = self.root / 'jars'
        staging.mkdir()
        payload = io.BytesIO()
        with zipfile.ZipFile(payload, 'w') as archive:
            for (loader, edition), name in reuse.gh.filenames(PLAN, target).items():
                path = staging / name
                fixtures.jar(path, target, loader, edition)
                archive.writestr(name, path.read_bytes())
        data = payload.getvalue()
        report = self.planning()['reuse']
        report['artifacts'] = [report['artifacts'][0]]
        report['artifacts'][0]['digest'] = 'sha256:' + hashlib.sha256(data).hexdigest()
        return data, report

    def restoring(self, data, report):
        def download(repo, artifact_id, destination):
            self.assertEqual(repo, REPO)
            Path(destination).write_bytes(data)
        with mock.patch.object(reuse, 'download', side_effect=download):
            return reuse.restore(report, self.root / 'bundle', PLAN, REPO)

    def test_restore_checks_digest_and_four_actual_jar_metadata(self):
        data, report = self.archive_and_report()
        result = self.restoring(data, report)
        self.assertEqual(len(result['restored'][0]['files']), 4)
        self.assertEqual(len(list((self.root / 'bundle').glob('*.jar'))), 4)
        with self.assertRaisesRegex(ValueError, 'overwrite'): self.restoring(data, report)

    def test_changed_digest_or_target_refused(self):
        data, report = self.archive_and_report()
        bad = copy.deepcopy(report)
        bad['artifacts'][0]['target']['ref'] = 'b' * 40
        with self.assertRaisesRegex(ValueError, 'metadata differs'): self.restoring(data, bad)
        bad = copy.deepcopy(report)
        bad['artifacts'][0]['digest'] = 'sha256:' + '0' * 64
        with self.assertRaisesRegex(ValueError, 'digest differs'): self.restoring(data, bad)
        self.assertFalse(list((self.root / 'bundle').glob('*.jar')))

    def test_archive_paths_duplicates_and_symlinks_rejected(self):
        data, report = self.archive_and_report()
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            members = [(i.filename, archive.read(i)) for i in archive.infolist()]
        for attack in ('traversal', 'extra', 'duplicate', 'symlink'):
            payload = io.BytesIO()
            with zipfile.ZipFile(payload, 'w') as archive:
                for index, (name, content) in enumerate(members):
                    if index == 0 and attack == 'traversal': name = '../' + name
                    if index == 0 and attack == 'duplicate': name = members[1][0]
                    info = zipfile.ZipInfo(name)
                    if index == 0 and attack == 'symlink': info.external_attr = 0o120777 << 16
                    archive.writestr(info, content)
                if attack == 'extra': archive.writestr('unexpected.jar', b'bad')
            bad = copy.deepcopy(report)
            bad['artifacts'][0]['digest'] = 'sha256:' + hashlib.sha256(payload.getvalue()).hexdigest()
            with self.subTest(attack=attack), self.assertRaises(ValueError):
                self.restoring(payload.getvalue(), bad)
        self.assertFalse(list((self.root / 'bundle').glob('*.jar')))

    def test_forged_jar_metadata_rejected_after_zip_digest_passes(self):
        data, report = self.archive_and_report()
        payload = io.BytesIO()
        with zipfile.ZipFile(io.BytesIO(data)) as source, zipfile.ZipFile(payload, 'w') as archive:
            for index, info in enumerate(source.infolist()):
                archive.writestr(info.filename, b'not a JAR' if index == 0 else source.read(info))
        report['artifacts'][0]['digest'] = 'sha256:' + hashlib.sha256(payload.getvalue()).hexdigest()
        with self.assertRaises(zipfile.BadZipFile): self.restoring(payload.getvalue(), report)


if __name__ == '__main__':
    unittest.main()
