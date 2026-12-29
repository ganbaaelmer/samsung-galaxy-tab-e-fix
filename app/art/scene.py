# Draws the kitchen scene for the tablet's home screen as SVG. Every object is drawn around its own base point (0,0) = middle of its bottom edge.
import math, random, sys
WALL_T, WALL_B, TILE, GROUT = '#FFF4DE', '#FFE4BF', '#FFEFD6', '#F0D3A8'
def g(x, y, body, s=1, r=0, extra=''): return f'<g transform="translate({x} {y}) rotate({r}) scale({s})" {extra}>{body}</g>'
def meander(x0, x1, y, h, col, w=3.4):
    """The Mongolian "alkhan khee" (hammer pattern) as one line."""
    u = h * 1.5; n = int((x1 - x0) // u); x = x0 + ((x1 - x0) - n * u) / 2; d = f'M{x:.1f},{y + h:.1f}'
    for i in range(n):
        a = x + i * u; d += f'V{y:.1f}H{a + u * .72:.1f}V{y + h * .66:.1f}H{a + u * .36:.1f}V{y + h * .36:.1f}M{a + u * .72:.1f},{y + h * .66:.1f}M{a:.1f},{y + h:.1f}H{a + u:.1f}'
    return f'<path d="{d}" fill="none" stroke="{col}" stroke-width="{w}" stroke-linejoin="round" stroke-linecap="round"/>'
def steam(x, y, h, w=9, o=.6, s=1): return f'<path d="M{x},{y} c{-16*s},{-h*.22} {18*s},{-h*.36} {2*s},{-h*.58} c{-12*s},{-h*.18} {8*s},{-h*.3} {4*s},{-h*.42}" fill="none" stroke="#fff" stroke-width="{w}" stroke-linecap="round" opacity="{o}" filter="url(#soft)"/>'
def pot():
    f = ''.join(f'<path d="M{x},-42 c-13,-7 -9,-19 -1,-{27 if i % 2 else 33} c2,8 13,13 10,24 c-1,5 -5,8 -9,9z" fill="url(#flame)"/><path d="M{x},-43 c-6,-4 -4,-10 0,-15 c1,5 6,6 5,11 c-1,2 -3,4 -5,4z" fill="#FFE27A"/>' for i, x in enumerate(range(-72, 80, 24)))
    return f'''
<ellipse cx="0" cy="3" rx="150" ry="9" fill="#7A4A25" opacity=".28"/>
<rect x="-126" y="-34" width="252" height="34" rx="9" fill="#4C4744"/><rect x="-126" y="-34" width="252" height="9" rx="4.5" fill="#6A6460"/>
<circle cx="0" cy="-13" r="8.5" fill="#D8D2CB"/><rect x="-1.6" y="-21" width="3.2" height="9" rx="1.6" fill="#4C4744"/><circle cx="-92" cy="-13" r="4" fill="#F2B441"/>
{f}<g fill="#37322F"><rect x="-104" y="-62" width="9" height="30" rx="3"/><rect x="95" y="-62" width="9" height="30" rx="3"/><rect x="-110" y="-68" width="220" height="8" rx="4"/></g>
<g fill="none" stroke="#9E3420" stroke-width="12" stroke-linecap="round"><path d="M-116,-172 c-40,-6 -46,34 -6,34"/><path d="M116,-172 c40,-6 46,34 6,34"/></g>
<path d="M-122,-196 L-112,-104 Q-107,-68 -74,-68 H74 Q107,-68 112,-104 L122,-196Z" fill="url(#pot)"/>
<path d="M-104,-184 L-97,-112 Q-95,-92 -84,-84" fill="none" stroke="#fff" stroke-width="10" stroke-linecap="round" opacity=".28"/>
<g opacity=".95">{meander(-108, 108, -154, 24, '#FFE3B8', 4)}</g><path d="M-116,-166H116 M-114,-120H114" stroke="#FFE3B8" stroke-width="3" opacity=".8"/>
<rect x="-130" y="-206" width="260" height="15" rx="7.5" fill="#F28A6C"/>
<path d="M-114,-206 Q-104,-250 0,-254 Q104,-250 114,-206Z" fill="url(#lid)"/><path d="M-88,-216 Q-74,-238 -26,-243" fill="none" stroke="#fff" stroke-width="7" stroke-linecap="round" opacity=".4"/>
<rect x="-7" y="-262" width="14" height="12" fill="#5B4636"/><rect x="-19" y="-275" width="38" height="16" rx="8" fill="#C98A57"/>
{steam(-52, -272, 120, 10, .75)}{steam(4, -292, 135, 12, .8, -1)}{steam(56, -270, 112, 9, .7)}'''
def buuz(x, y, s=1): return g(x, y, '''<path d="M-30,0 C-36,-20 -18,-36 0,-37 C18,-36 36,-20 30,0 Q0,9 -30,0Z" fill="#FFF9EF"/><path d="M8,5 C30,2 34,-18 14,-33 C24,-14 20,-4 8,5Z" fill="#EBD5B6" opacity=".8"/>
<g fill="none" stroke="#DDBF97" stroke-width="2.4" stroke-linecap="round"><path d="M-5,-33 C-14,-25 -20,-15 -21,-6"/><path d="M-2,-32 C-6,-22 -8,-13 -8,-3"/><path d="M3,-32 C6,-22 7,-13 6,-3"/><path d="M6,-33 C14,-25 19,-16 20,-7"/></g><ellipse cx="0" cy="-34" rx="7.5" ry="3.8" fill="#B97443"/><ellipse cx="0" cy="-34.6" rx="4.4" ry="1.8" fill="#8A4F2A"/>''', s)
def steamer():
    return f'''<ellipse cx="0" cy="3" rx="118" ry="8" fill="#7A4A25" opacity=".28"/>
<path d="M-104,-70 V-8 Q-104,0 -96,0 H96 Q104,0 104,-8 V-70Z" fill="url(#bamboo)"/><g fill="#B47A3E"><rect x="-104" y="-52" width="208" height="7"/><rect x="-104" y="-17" width="208" height="7"/></g>
<g stroke="#C08A4E" stroke-width="2" opacity=".6">{''.join(f'<path d="M{x},-43V-19"/>' for x in range(-90, 100, 18))}</g>
<ellipse cx="0" cy="-70" rx="104" ry="21" fill="#EBC189"/><ellipse cx="0" cy="-70" rx="92" ry="15.5" fill="#A66C35"/>
{buuz(-46, -76, .86)}{buuz(4, -80, .86)}{buuz(52, -76, .86)}{buuz(-68, -66, .92)}{buuz(-22, -62, .98)}{buuz(28, -62, .98)}{buuz(70, -66, .9)}
<path d="M-104,-70 A104,21 0 0 0 104,-70 L92,-70 A92,15.5 0 0 1 -92,-70Z" fill="#EBC189"/><path d="M-104,-70 A104,21 0 0 0 104,-70" fill="none" stroke="#D3A262" stroke-width="2"/>
{steam(-34, -124, 96, 9, .75)}{steam(30, -128, 108, 10, .75, -1)}'''
def spoon(r, L, c='#D9A066', head='spoon'):
    h = {'spoon': f'<ellipse cx="0" cy="{-L}" rx="17" ry="25" fill="{c}"/><ellipse cx="0" cy="{-L-1}" rx="10.5" ry="17" fill="#B97E47"/>', 'spat': f'<path d="M-16,{-L+20} L-19,{-L-24} Q0,{-L-34} 19,{-L-24} L16,{-L+20} Q0,{-L+30} -16,{-L+20}Z" fill="{c}"/><path d="M-6,{-L+10}V{-L-15} M6,{-L+10}V{-L-15}" stroke="#B97E47" stroke-width="4.5" stroke-linecap="round"/>',
         'fork': f'<path d="M-15,{-L+16} V{-L-20} M-5,{-L+16} V{-L-24} M5,{-L+16} V{-L-24} M15,{-L+16} V{-L-20}" stroke="{c}" stroke-width="6.4" stroke-linecap="round"/><path d="M-18,{-L+8} Q-16,{-L+32} 0,{-L+34} Q16,{-L+32} 18,{-L+8}Z" fill="{c}"/>'}[head]
    return f'<g transform="rotate({r} 0 -40)"><rect x="-5" y="{-L+14}" width="10" height="{L-20}" rx="5" fill="{c}"/>{h}</g>'
def crock():
    return f'''<ellipse cx="0" cy="3" rx="64" ry="7" fill="#7A4A25" opacity=".28"/>{spoon(-19, 214, '#C98A57', 'spat')}{spoon(17, 208, '#E0B07A', 'fork')}{spoon(-3, 232)}
<path d="M-50,-116 H50 L46,-10 Q45,0 35,0 H-35 Q-45,0 -46,-10Z" fill="url(#crock)"/><rect x="-55" y="-124" width="110" height="14" rx="7" fill="#FFFDF8"/>
<path d="M-49,-86H49 M-48,-48H48" stroke="#2F6F8F" stroke-width="3.4"/>{meander(-46, 46, -78, 21, '#2F6F8F', 3.4)}<path d="M-36,-100 L-33,-14" stroke="#fff" stroke-width="6" stroke-linecap="round" opacity=".7"/>'''
def board():
    return '''<path d="M-66,0 Q-74,0 -74,-10 V-168 Q-74,-186 -56,-186 H-22 Q-16,-186 -15,-194 L-13,-222 Q-12,-238 0,-238 Q12,-238 13,-222 L15,-194 Q16,-186 22,-186 H56 Q74,-186 74,-168 V-10 Q74,0 66,0Z" fill="url(#board)"/><circle cx="0" cy="-219" r="6.5" fill="#FFE9CB"/>
<g fill="none" stroke="#B87C46" stroke-width="2.6" opacity=".55" stroke-linecap="round"><path d="M-48,-170 C-42,-120 -54,-70 -46,-14"/><path d="M-20,-172 C-14,-130 -26,-80 -18,-12"/><path d="M12,-172 C20,-120 6,-70 14,-14"/><path d="M42,-170 C48,-130 38,-60 46,-16"/></g><path d="M-66,-12 V-166 Q-66,-178 -54,-178" fill="none" stroke="#fff" stroke-width="4" opacity=".35" stroke-linecap="round"/>'''
def leaf(x, y, r, s, c, c2): return f'<g transform="translate({x:.1f} {y:.1f}) rotate({r:.0f}) scale({s:.2f})"><path d="M0,0 C19,-9 21,-36 0,-54 C-21,-36 -19,-9 0,0Z" fill="{c}"/><path d="M0,-3V-44" stroke="{c2}" stroke-width="2.6" stroke-linecap="round"/><path d="M0,0 C19,-9 21,-36 0,-54Z" fill="#234F2B" opacity=".12"/></g>'
def basil(seed=4):
    rnd = random.Random(seed); out = ''
    greens = [('#4E8A4B', '#7DB56F'), ('#5F9F55', '#93C983'), ('#76B565', '#A9DB97'), ('#3F7A43', '#6CA864')]
    for ring, (n, rad, s) in enumerate([(9, 58, 1.0), (8, 42, .95), (7, 26, .9), (4, 10, .8)]):
        for i in range(n):
            a = -80 + 160 * i / (n - 1) + rnd.uniform(-7, 7); q = math.radians(a - 90)
            c = greens[(ring + i + rnd.randint(0, 1)) % 4]; out += leaf(rad * math.cos(q) * .95, -104 + rad * math.sin(q) * .9 + ring * 5, a + rnd.uniform(-12, 12), s * rnd.uniform(.86, 1.06), *c)
    return f'''<ellipse cx="0" cy="3" rx="62" ry="7" fill="#7A4A25" opacity=".28"/>{out}<path d="M-46,-70 H46 L36,-8 Q34,0 26,0 H-26 Q-34,0 -36,-8Z" fill="url(#terra)"/><rect x="-54" y="-86" width="108" height="21" rx="6" fill="#E9966A"/><rect x="-54" y="-68" width="108" height="5" fill="#A9552F" opacity=".35"/><path d="M-38,-58 L-31,-12" stroke="#fff" stroke-width="5" opacity=".3" stroke-linecap="round"/>'''
def tomato(): return '''<ellipse cx="0" cy="2" rx="34" ry="5" fill="#7A4A25" opacity=".28"/><path d="M0,-52 C30,-60 42,-38 38,-22 C34,-4 16,0 0,0 C-16,0 -34,-4 -38,-22 C-42,-38 -30,-60 0,-52Z" fill="url(#tom)"/><path d="M-26,-36 C-24,-44 -16,-47 -11,-46" fill="none" stroke="#fff" stroke-width="5" stroke-linecap="round" opacity=".55"/><path d="M0,-51 L-15,-57 L-6,-49 L-13,-40 L-1,-46 L9,-39 L6,-49 L16,-56Z" fill="#4E8A4B"/><path d="M0,-50 q1,-8 6,-11" stroke="#3F7A43" stroke-width="4" fill="none" stroke-linecap="round"/>'''
def carrot(): return '''<g transform="rotate(-78)"><g fill="none" stroke-width="7" stroke-linecap="round"><path d="M0,-112 C-10,-130 -20,-136 -26,-152" stroke="#5F9F55"/><path d="M0,-112 C0,-132 -3,-146 -2,-164" stroke="#76B565"/><path d="M0,-112 C10,-130 16,-138 22,-152" stroke="#4E8A4B"/></g><path d="M0,0 C-7,-18 -19,-72 -18,-98 C-18,-112 -8,-116 0,-116 C8,-116 18,-112 18,-98 C19,-72 7,-18 0,0Z" fill="url(#car)"/><g stroke="#C9601B" stroke-width="2.6" stroke-linecap="round" opacity=".7"><path d="M-15,-88h11"/><path d="M4,-74h9"/><path d="M-11,-56h9"/><path d="M1,-42h7"/></g></g>'''
def onion(): return '''<ellipse cx="0" cy="2" rx="30" ry="5" fill="#7A4A25" opacity=".28"/><path d="M0,-66 C4,-52 36,-48 35,-24 C34,-6 16,0 0,0 C-16,0 -34,-6 -35,-24 C-36,-48 -4,-52 0,-66Z" fill="url(#oni)"/><g fill="none" stroke="#A85A6E" stroke-width="2.4" opacity=".6"><path d="M-1,-56 C-20,-42 -24,-18 -12,-2"/><path d="M1,-56 C20,-42 24,-18 12,-2"/><path d="M0,-56V-1"/></g><path d="M0,-62 q-3,-10 -8,-14 M0,-62 q2,-10 8,-13" stroke="#C98A57" stroke-width="3.6" fill="none" stroke-linecap="round"/>'''
def mush(): return '''<ellipse cx="0" cy="1" rx="24" ry="4" fill="#7A4A25" opacity=".28"/><path d="M-10,-26 C-12,-10 -14,0 -9,0 H9 C14,0 12,-10 10,-26Z" fill="#F6E7D0"/><path d="M-32,-24 C-32,-50 -14,-58 0,-58 C14,-58 32,-50 32,-24 C32,-18 -32,-18 -32,-24Z" fill="#D8A878"/><path d="M-20,-38 C-17,-46 -10,-50 -4,-51" stroke="#fff" stroke-width="4.6" stroke-linecap="round" opacity=".5" fill="none"/>'''
def bowls():
    b = lambda y, w, c: f'<path d="M{-w},{y-44} C{-w+2},{y-14} {-w*.52},{y} {-w*.4},{y} H{w*.4} C{w*.52},{y} {w-2},{y-14} {w},{y-44}Z" fill="{c}"/><rect x="{-w-3}" y="{y-50}" width="{2*w+6}" height="9" rx="4.5" fill="#fff"/>'
    return f'''<ellipse cx="0" cy="3" rx="56" ry="6" fill="#7A4A25" opacity=".28"/>{b(0, 66, 'url(#bowl)')}<path d="M-52,-22 Q0,-17 52,-22 M-45,-14 Q0,-9 45,-14" fill="none" stroke="#C2452D" stroke-width="3.2"/>{b(-32, 63, 'url(#bowl)')}{meander(-48, 48, -68, 17, '#2F6F8F', 3)}'''
def hook(): return '<path d="M0,-9 c-7,0 -7,11 0,11 c6,0 6,11 0,12" fill="none" stroke="#8B8379" stroke-width="3.4" stroke-linecap="round"/>'
STEEL = '#A9B0B4'
def ladle(): return hook() + f'<rect x="-4.5" y="12" width="9" height="92" rx="4.5" fill="url(#steel)"/><path d="M-27,100 H27 C27,124 15,134 0,134 C-15,134 -27,124 -27,100Z" fill="url(#steel)"/><ellipse cx="0" cy="100" rx="27" ry="6" fill="#878F94"/><path d="M-18,110 q3,12 12,17" stroke="#fff" stroke-width="4" opacity=".6" fill="none" stroke-linecap="round"/>'
def whisk(): return hook() + '<rect x="-6" y="12" width="12" height="50" rx="6" fill="#C98A57"/><g fill="none" stroke="#98A0A5" stroke-width="3"><path d="M0,60 C-32,84 -30,132 0,136 C30,132 32,84 0,60Z"/><path d="M0,60 C-17,84 -16,130 0,136 C16,130 17,84 0,60Z"/><path d="M0,60V136"/></g><rect x="-7.5" y="56" width="15" height="9" rx="3" fill="#98A0A5"/>'
def turner(): return hook() + '<rect x="-4.5" y="12" width="9" height="70" rx="4.5" fill="#5B4636"/><path d="M-22,82 H22 L25,130 Q25,137 18,137 H-18 Q-25,137 -25,130Z" fill="url(#steel)"/><path d="M-11,94V124 M0,94V124 M11,94V124" stroke="#FFEBCF" stroke-width="5" stroke-linecap="round"/>'
def pan(): return hook() + '<rect x="-7" y="10" width="14" height="66" rx="7" fill="#5B4636"/><circle cx="0" cy="108" r="42" fill="#3F3A37"/><circle cx="0" cy="108" r="33" fill="#57504C"/><path d="M-20,92 A26,26 0 0 1 4,83" stroke="#fff" stroke-width="5" opacity=".35" fill="none" stroke-linecap="round"/>'
def herbs():
    out = ''.join(leaf(dx, 34 + dy, 180 + r, s, c, c2) for dx, dy, r, s, c, c2 in [(-15, 6, 26, 1.05, '#5F9F55', '#93C983'), (15, 6, -26, 1.05, '#4E8A4B', '#7DB56F'), (-9, 24, 12, 1.2, '#76B565', '#A9DB97'), (10, 24, -12, 1.2, '#5F9F55', '#93C983'), (0, 36, 0, 1.25, '#4E8A4B', '#7DB56F')])
    return hook() + f'<path d="M0,12 L-9,42 M0,12 L9,42 M0,12V46" stroke="#4E8A4B" stroke-width="4.4" stroke-linecap="round"/>{out}<rect x="-9" y="25" width="18" height="9" rx="4" fill="#D9A066"/>'
def rail(x0, x1, y, items):
    out = f'<g filter="url(#drop)"><rect x="{x0}" y="{y-5}" width="{x1-x0}" height="9" rx="4.5" fill="url(#brass)"/><circle cx="{x0+16}" cy="{y}" r="10" fill="#C08C3C"/><circle cx="{x1-16}" cy="{y}" r="10" fill="#C08C3C"/></g>'
    return out + ''.join(g(x, y, f(), s, extra='filter="url(#drop)"') for f, x, s in items)
def counter(w, h, y):
    n = 3 if w < 1000 else 5; p = 20; dw = (w - p * (n + 1)) / n
    d = ''.join(f'<rect x="{p + i * (dw + p):.0f}" y="{y+74}" width="{dw:.0f}" height="{h}" rx="9" fill="#8DB094"/><rect x="{p + i * (dw + p):.0f}" y="{y+74}" width="{dw:.0f}" height="5" rx="2.5" fill="#B4CFB5" opacity=".9"/><rect x="{p + i * (dw + p) + dw / 2 - 27:.0f}" y="{y+98}" width="54" height="10" rx="5" fill="#EDBE58"/><rect x="{p + i * (dw + p) + dw / 2 - 27:.0f}" y="{y+105}" width="54" height="5" rx="2.5" fill="#A87923" opacity=".55"/>' for i in range(n))
    return f'''<rect x="0" y="{y-16}" width="{w}" height="50" fill="url(#top)"/><g stroke="#B87745" stroke-width="2" opacity=".35"><path d="M0,{y+2}H{w*.42:.0f} M{w*.5:.0f},{y+8}H{w} M{w*.12:.0f},{y+20}H{w*.8:.0f}"/></g><rect x="0" y="{y+34}" width="{w}" height="20" fill="#A8683A"/><rect x="0" y="{y+34}" width="{w}" height="4" fill="#C98C5A"/>
<rect x="0" y="{y+54}" width="{w}" height="{h}" fill="#769B7E"/><rect x="0" y="{y+54}" width="{w}" height="13" fill="#4B6B53" opacity=".45"/>{d}'''
def defs(w, h, tile_from, tile_to):
    lin = lambda i, a, b, c=None, v=False: f'<linearGradient id="{i}" x1="0" y1="0" x2="{0 if v else 1}" y2="{1 if v else 0}"><stop offset="0" stop-color="{a}"/>' + (f'<stop offset=".5" stop-color="{b}"/><stop offset="1" stop-color="{c}"/>' if c else f'<stop offset="1" stop-color="{b}"/>') + '</linearGradient>'
    return '<defs>' + lin('wall', WALL_T, WALL_B, v=True) + lin('pot', '#E96A4E', '#D44E34', '#A83A24') + lin('lid', '#F08A6E', '#DB5A40', '#B4432B') + lin('bamboo', '#EBC189', '#D9A566', '#BC8344') + lin('crock', '#FFFDF7', '#F3E8D6', '#DCCBB0') + lin('board', '#E6B47E', '#D59A60') + lin('terra', '#E58F63', '#CF7146', '#AC5730') + lin('car', '#F9A04A', '#EE7D27', '#D9651A') + lin('oni', '#E8A6B4', '#C97389', '#A65369') + lin('bowl', '#FFFFFF', '#F6F0E6', '#DDD2C2') + lin('steel', '#D5DADC', '#A9B0B4', '#838B90') + lin('brass', '#F3CF7C', '#C08C3C', v=True) + lin('top', '#E8B27C', '#D29460', v=True) + lin('flame', '#F9B233', '#EE6A22', v=True) + f'''
<radialGradient id="tom" cx=".36" cy=".3" r=".8"><stop offset="0" stop-color="#F7755B"/><stop offset=".55" stop-color="#DF4630"/><stop offset="1" stop-color="#B63020"/></radialGradient><radialGradient id="glow" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#fff" stop-opacity=".95"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>
<filter id="soft" x="-60%" y="-20%" width="220%" height="140%"><feGaussianBlur stdDeviation="2.6"/></filter><filter id="drop" x="-40%" y="-20%" width="190%" height="160%"><feDropShadow dx="6" dy="8" stdDeviation="5" flood-color="#8A5626" flood-opacity=".26"/></filter>
<pattern id="tiles" width="104" height="104" patternUnits="userSpaceOnUse"><rect width="104" height="104" fill="{TILE}"/><g stroke="{GROUT}" stroke-width="3" fill="none"><path d="M0,1.5H104 M0,53.5H104 M1.5,0V52 M53.5,52V104"/></g><path d="M7,7H94 M59,59H99 M4,59H46" stroke="#fff" stroke-width="3" opacity=".75" stroke-linecap="round"/></pattern>
<linearGradient id="fade" x1="0" y1="0" x2="0" y2="1"><stop offset="{tile_from/h:.3f}" stop-color="#000"/><stop offset="{tile_to/h:.3f}" stop-color="#fff"/></linearGradient><mask id="tm"><rect width="{w}" height="{h}" fill="url(#fade)"/></mask></defs>'''
def page(w, h, body): return f'<!DOCTYPE html><meta charset="utf-8"><style>html,body{{margin:0;background:#FFF4DE;overflow:hidden}}svg{{display:block}}</style><svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">{body}</svg>'
S = 'filter="url(#drop)"'
def portrait():
    w, h, y = 800, 1280, 1134
    return page(w, h, defs(w, h, 690, 860) + f'<rect width="{w}" height="{h}" fill="url(#wall)"/><ellipse cx="400" cy="250" rx="520" ry="330" fill="url(#glow)" opacity=".8"/><rect width="{w}" height="{h}" fill="url(#tiles)" mask="url(#tm)"/>'
        + rail(40, 760, 790, [(ladle, 96, .92), (turner, 178, .9), (herbs, 262, .86), (whisk, 548, .9), (herbs, 628, .8), (pan, 706, .88)]) + counter(w, h - y - 54, y)
        + g(96, y + 4, board(), .86, -4, S) + g(180, y + 10, crock(), .86, extra=S) + g(396, y + 14, pot(), .92) + g(607, y + 16, steamer(), .82) + g(724, y + 8, basil(), .73)
        + g(214, y + 27, carrot(), .66) + g(44, y + 25, tomato(), .82) + g(250, y + 27, onion(), .66))
def landscape():
    w, h, y = 1280, 800, 678
    return page(w, h, defs(w, h, 330, 500) + f'<rect width="{w}" height="{h}" fill="url(#wall)"/><ellipse cx="640" cy="180" rx="760" ry="260" fill="url(#glow)" opacity=".8"/><rect width="{w}" height="{h}" fill="url(#tiles)" mask="url(#tm)"/>' + counter(w, h - y - 54, y)
        + g(92, y + 4, board(), .8, -4, S) + g(188, y + 10, crock(), .84, extra=S) + g(470, y + 14, pot(), .8) + g(300, y + 24, tomato(), .84) + g(248, y + 25, carrot(), .6)
        + g(740, y + 14, steamer(), .84) + g(930, y + 14, bowls(), .95) + g(1020, y + 25, onion(), .7) + g(1080, y + 26, mush(), .74) + g(1190, y + 6, basil(), .96))
def square():
    w, h, y = 1280, 1280, 1134
    return page(w, h, defs(w, h, 690, 860) + f'<rect width="{w}" height="{h}" fill="url(#wall)"/><ellipse cx="640" cy="250" rx="760" ry="330" fill="url(#glow)" opacity=".8"/><rect width="{w}" height="{h}" fill="url(#tiles)" mask="url(#tm)"/>'
        + rail(40, 1240, 790, [(pan, 90, .88), (ladle, 336, .92), (turner, 418, .9), (herbs, 502, .86), (whisk, 788, .9), (herbs, 868, .8), (pan, 946, .88), (ladle, 1180, .9)]) + counter(w, h - y - 54, y)
        + g(330, y + 4, board(), .86, -4, S) + g(416, y + 10, crock(), .86, extra=S) + g(636, y + 14, pot(), .92) + g(847, y + 16, steamer(), .82) + g(964, y + 8, basil(), .73)
        + g(454, y + 27, carrot(), .66) + g(284, y + 25, tomato(), .82) + g(490, y + 27, onion(), .66) + g(130, y + 14, bowls(), 1) + g(215, y + 25, mush(), .74) + g(1120, y + 14, bowls(), 1) + g(1215, y + 25, tomato(), .8))
def icon():
    return page(192, 192, defs(192, 192, 0, 1) + '<circle cx="96" cy="96" r="94" fill="#FFE9C8"/><circle cx="96" cy="96" r="94" fill="none" stroke="#F0C98F" stroke-width="4"/>' + g(96, 166, pot(), .52)).replace('background:#FFF4DE', 'background:transparent')
def fast():
    """A tablet with a lightning bolt: the icon of the guided screen."""
    body = '<g transform="rotate(-8 96 96)"><rect x="49" y="34" width="94" height="128" rx="13" fill="#7A4A25" opacity=".22" transform="translate(4 6)"/><rect x="49" y="32" width="94" height="128" rx="13" fill="#4C4744"/><rect x="58" y="43" width="76" height="100" rx="4" fill="url(#wall)"/><rect x="84" y="149" width="24" height="5.5" rx="2.7" fill="#8B8379"/><path d="M105,50 L73,99 H93 L85,136 L120,84 H99Z" fill="url(#pot)" stroke="#93301D" stroke-width="2.6" stroke-linejoin="round"/></g>'
    return page(192, 192, defs(192, 192, 0, 1) + '<circle cx="96" cy="96" r="94" fill="#FFE9C8"/><circle cx="96" cy="96" r="94" fill="none" stroke="#F0C98F" stroke-width="4"/>' + body).replace('background:#FFF4DE', 'background:transparent')
if __name__ == '__main__':
    for n, f in (('port', portrait), ('land', landscape), ('square', square), ('icon', icon), ('fast', fast)): open(f'{sys.argv[1]}/{n}.html', 'w', encoding='utf-8').write(f())
