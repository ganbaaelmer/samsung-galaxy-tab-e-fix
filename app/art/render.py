# render.py <folder>: draws the pages made by scene.py into PNG files with the Edge browser that is part of Windows.
import subprocess, sys, os, concurrent.futures as cf
d = os.path.abspath(sys.argv[1]); edge = r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'
def shot(a):
    n, w, h = a
    subprocess.run([edge, '--headless=new', '--disable-gpu', '--hide-scrollbars', '--no-first-run', f'--user-data-dir={d}\\edge_{n}', '--force-device-scale-factor=1', '--default-background-color=00000000',
                    f'--window-size={w},{h}', f'--screenshot={d}\\{n}.png', f'file:///{d}\\{n}.html'.replace('\\', '/')], timeout=50, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    return n, os.path.getsize(f'{d}\\{n}.png')
with cf.ThreadPoolExecutor(4) as x: print(*x.map(shot, [('port', 800, 1280), ('land', 1280, 800), ('square', 1280, 1280), ('icon', 192, 192), ('fast', 192, 192)]))
