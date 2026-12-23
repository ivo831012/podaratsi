import subprocess as sp, re, time, os
os.makedirs('app/shots',exist_ok=True)
log=open('app/shots/emu.txt.png','w')
def P(*a): print(*a,flush=True); print(*a,file=log,flush=True)
def sh(c,t=90):
    try: return sp.run(['adb','shell',c],capture_output=True,text=True,timeout=t).stdout
    except Exception as e: return 'ERR %s'%e
def shot(n): 
    with open(f'app/shots/emu-{n}.png','wb') as f: sp.run(['adb','exec-out','screencap','-p'],stdout=f,timeout=60)
def nodes():
    for _ in range(4):
        sh('uiautomator dump /sdcard/u.xml'); x=sh('cat /sdcard/u.xml')
        if '<node' in x: break
        time.sleep(1)
    r=[]
    for m in re.finditer(r'<node [^>]*>',x):
        n=m.group(0); g=lambda k:(re.search(k+r'="([^"]*)"',n) or [0,''])[1]
        b=list(map(int,re.findall(r'-?\d+',g('bounds')))); r.append((g('text') or g('content-desc'),g('class'),b))
    return r
def texts(): return [t for t,_,_ in nodes() if t]
def tap(q,cls=None,last=False,w=2.0):
    for _ in range(5):
        l=[b for t,c,b in nodes() if (q in t if q[0]!='=' else t==q[1:]) and (cls is None or cls in c) and b[3]>b[1]]
        if l:
            b=l[-1 if last else 0]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(w); return True
        time.sleep(1.5)
    P('НЯМА', q, texts()[:40]); return False
def wait(q,s=60):
    e=time.time()+s
    while time.time()<e:
        if any(q in t or q in c for t,c,_ in nodes()): return True
        time.sleep(2)
    P('НЕ ДОЧАКАХ',q,texts()[:20]); return False
def ok(n,c): P(('OK  ' if c else 'FAIL ')+n)
A='bg.ivo.podaratsi'
sh('settings put global hide_error_dialogs 1'); time.sleep(20)
P(sp.run(['adb','install','Podaratsi.apk'],capture_output=True,text=True).stdout)
sh(f'monkey -p {A} -c android.intent.category.LAUNCHER 1'); wait('Добави първия',60)
sp.run(['adb','push','sample.png','/sdcard/Pictures/s.png']); sh('content call --uri content://media --method scan_volume --arg external_primary'); time.sleep(3)
q=sh('content query --uri content://media/external/images/media --projection _id:_display_name'); P(q); u='content://media/external/images/media/'+re.findall(r'_id=(\d+)',q)[-1]
S=f'am start -a android.intent.action.SEND -t image/png --eu android.intent.extra.STREAM {u} -n {A}/.MainActivity'
# без хора: първо човек, после споделеното
P(sh(S+f' -d {u} --grant-read-uri-permission')); time.sleep(4); shot('a-first')
b=[b for t,c,b in nodes() if 'EditText' in c][0]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); sh('input text Ivan'); time.sleep(1); tap('Запази',last=True,w=5); shot('b-idea'); P(texts()[:30])
if any('Allow' in x for x in texts()): tap('=Allow',w=3); shot('b2')
ok('споделената снимка влиза', any('Виж снимката' in x for x in texts())); tap('Виж снимката',w=3); shot('c-viewer'); tap('Затвори',last=True)
b=[b for t,c,b in nodes() if 'EditText' in c][0]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); sh('input text Vase'); sh('input keyevent 4'); time.sleep(1); tap('Запази идеята',w=2); shot('d-saved')
sh(S); time.sleep(2.5); shot('e-noaccess'); sh('input keyevent 4'); time.sleep(1)
tap('Снимай',w=6); shot('f-camera'); P(texts()[:20])
for q in ('NEXT','Next','Allow','While using'): 
    if any(q == x for x in texts()): tap('='+q,w=3)
sh('input keyevent 27'); time.sleep(5); shot('g-shutter'); P(texts()[:20])
tap('Done',w=5); shot('h-after'); P(texts()[:20]); ok('няма срив','FATAL' not in sh('logcat -d -b crash'))
