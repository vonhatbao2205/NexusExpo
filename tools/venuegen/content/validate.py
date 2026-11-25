"""Check the authored venue catalogue independently of the generator."""
import json
import re
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent
ZONES = 'SPACE ROBOTICS GAMING DIGITAL_ARTS MOBILITY GREEN'.split()
ISO = set('VN JP KR SG TH MY ID PH IN BD KH LK TW IT SI GB IE PL LT LV ES PT BE AT SE DK FI CZ FR GR BR CA US CL CO MX AR UY CR KE GH MA ZA AU NZ SN TN'.split())
names = set()


def read(name):
    return json.loads((ROOT / (name + '.json')).read_text(encoding='utf-8'))


def identity(value):
    assert value.strip() and value.casefold() not in names, value
    names.add(value.casefold())


def items(values, low, high, limit=None):
    assert low <= len(values) <= high and len(set(values)) == len(values), values
    assert all(isinstance(v, str) and v.strip() and (not limit or len(v) <= limit) for v in values), values


def prose(value, low, high, sentences):
    assert low <= len(value) <= high, value
    assert sum(value.count(end) for end in '.!?') in sentences, value


exhibitors = read('exhibitors')
assert set(exhibitors) == set(ZONES + ['LAUNCHPAD'])
for zone, group in exhibitors.items():
    assert len(group) == (45 if zone == 'LAUNCHPAD' else 40)
    for e in group:
        identity(e['name'])
        prose(e['description'], 220, 380, (2, 3))
        assert e['category'] and 0 < len(e['tagline']) <= 60 and e['country'] in ISO
        assert re.fullmatch(r'#[0-9A-F]{6}', e['brandColor']) and re.fullmatch('[A-Z]{1,2}', e['monogram'])
        items(e['products'], 3, 3, 40)
        items(e['demos'], 2, 2, 48)
        items(e['tags'], 3, 5)
        assert all(t == t.lower() for t in e['tags'])
        if zone == 'LAUNCHPAD':
            assert e['theme'] in ZONES

sessions = read('sessions')
assert set(sessions) == set(ZONES + ['CORE', 'SUMMIT', 'WORKSHOPS'])
core = sessions.pop('CORE')
assert set(core) == {'keynotes', 'shows'}
languages = Counter()
for group, rows in (sessions | core).items():
    assert len(rows) == {'keynotes': 12, 'shows': 3, 'WORKSHOPS': 36}.get(group, 18)
    kinds = Counter()
    for s in rows:
        identity(s['title'])
        assert len(s['title']) <= 70
        prose(s['description'], 200, 360, (2, 3))
        assert s['level'] in ['Beginner', 'Intermediate', 'Advanced', 'All levels']
        assert s['language'] in ['VI', 'EN'] and type(s['speakers']) is int and 0 <= s['speakers'] <= 3
        assert s['kind'] in {'keynotes': ['KEYNOTE'], 'shows': ['SHOW'], 'WORKSHOPS': ['WORKSHOP'], 'SUMMIT': ['PANEL','TALK']}.get(group, ['SHOW','TALK','PANEL','DEMO'])
        kinds[s['kind']] += 1
        languages[s['language']] += 1
        items(s['tags'], 2, 4)
        if group in ['SUMMIT', 'WORKSHOPS']:
            assert s['zone'] in ZONES
    if group in ZONES:
        assert kinds['SHOW'] == 2 and len(kinds) == 4

speakers = read('speakers')
assert len(speakers) == 110
for p in speakers:
    identity(p['name'])
    assert p['title'] and p['company']
    prose(p['bio'], 1, 220, (1, 2))
rooms = read('meeting_rooms')
assert len(rooms) == 16
for r in rooms:
    identity(r['name'])
    assert r['description'].count('.') == 1
    items(r['amenities'], 3, 4)
print(f'PASS: 285 exhibitors, 177 sessions ({languages["VI"]} VI), 110 speakers, 16 rooms, {len(names)} unique names/titles.')
