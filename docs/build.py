# Makes the website in this folder from the README files of the main folder: python docs/build.py
# Needs: pip install markdown
import html
import re
from pathlib import Path

import markdown

DOCS = Path(__file__).resolve().parent
ROOT = DOCS.parent
SITE = 'https://ganbaaelmer.website/samsung-galaxy-tab-e-fix/'  # GitHub Pages; ganbaaelmer.github.io leads here too
REPO = 'https://github.com/ganbaaelmer/samsung-galaxy-tab-e-fix'

# language: README, folder on the website, name, title and description for search engines
PAGES = {
    'en': ('README.md', '', 'English',
           'Samsung Galaxy Tab E slow or freezing? Fix it in 10 minutes',
           'Is your Samsung Galaxy Tab E (SM-T375S, Android 6) slow, lagging or freezing? This free app makes it fast again '
           'in 10 minutes. No computer, no root.'),
    'ko': ('README.ko.md', 'ko/', '한국어',
           '갤럭시 탭 E 느려짐·멈춤 10분 만에 해결 (SM-T375S)',
           '갤럭시 탭 E 8.0(SM-T375S, SM-T375L, SM-T378K)이 느려지거나 버벅이고 멈추나요? 무료 앱으로 10분 만에 다시 빨라집니다. '
           '컴퓨터도 루팅도 필요 없습니다.'),
    'mn': ('README.mn.md', 'mn/', 'Монгол',
           'Samsung Galaxy Tab E удаан, гацаж байвал 10 минутад засах нь',
           'Samsung Galaxy Tab E (SM-T375S, Android 6) удаан, гацаад байвал энэ үнэгүй апп 10 минутад дахин хурдан болгоно. '
           'Компьютер, root хэрэггүй.'),
}

PAGE = '''<!DOCTYPE html>
<html lang="{lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title>
<meta name="description" content="{description}">
<link rel="canonical" href="{url}">
{alternates}
<meta property="og:type" content="website">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{description}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{site}images/card.png">
<meta name="twitter:card" content="summary_large_image">
<meta name="theme-color" content="#fff3dc">
<link rel="icon" type="image/png" href="{up}images/icon.png">
<link rel="stylesheet" href="{up}style.css">
</head>
<body>
<header>
<a class="name" href="{up}{folder}"><img src="{up}images/icon.png" alt="" width="36" height="36">Tab E Fix</a>
<nav>{languages}</nav>
</header>
<main>
{body}
</main>
</body>
</html>
'''


def link(target: str, up: str) -> str:
    """Links and pictures of a README lead to the right place on the website."""
    for readme, folder, *_ in PAGES.values():
        if target == readme:
            return (up + folder) or './'
    if target.startswith('docs/'):
        return up + target[len('docs/'):]
    if re.match(r'https?:|#', target):
        return target
    kind = 'blob' if '.' in target or target == 'LICENSE' else 'tree'
    return f'{REPO}/{kind}/main/{target}'


for lang, (readme, folder, _, title, description) in PAGES.items():
    up = '../' if folder else ''
    text = (ROOT / readme).read_text(encoding='utf-8')
    text, removed = re.subn(r'\n(\*\*English\*\*|\[English\])[^\n]*\n', '\n', text, count=1)  # the page has its own links
    assert removed, f'{readme}: no line with the languages'
    body = markdown.markdown(text, extensions=['tables', 'sane_lists'])
    body = re.sub(r'(href|src)="([^"]+)"', lambda m: f'{m[1]}="{html.escape(link(m[2], up))}"', body)
    body = body.replace(' width="24%"', ' width="480" height="768"').replace('<p align="center">', '<p class="pictures">')
    body = body.replace('Tab E', 'Tab&nbsp;E')
    body = body.replace('<table>', '<div class="table"><table>').replace('</table>', '</table></div>')
    page = PAGE.format(
        lang=lang, title=html.escape(title), description=html.escape(description), url=SITE + folder, site=SITE, up=up,
        folder=folder, body=body,
        alternates='\n'.join(f'<link rel="alternate" hreflang="{code}" href="{SITE}{other[1]}">'
                             for code, other in [*PAGES.items(), ('x-default', PAGES['en'])]),
        languages=' '.join(f'<span>{other[2]}</span>' if code == lang else
                           f'<a href="{(up + other[1]) or "./"}" lang="{code}">{other[2]}</a>' for code, other in PAGES.items()))
    target = DOCS / folder / 'index.html'
    target.parent.mkdir(exist_ok=True)
    target.write_text(page, encoding='utf-8', newline='\n')
    print(target.relative_to(ROOT), len(page))
