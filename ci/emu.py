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
sh('settings put global window_animation_scale 1'); 
P(sp.run(['adb','install','old.apk'],capture_output=True,text=True).stdout)
sh(f'monkey -p {A} -c android.intent.category.LAUNCHER 1'); wait('Добави първия',90); shot('01-old-empty')
tap('Добави първия човек'); wait('EditText')
e=[b for t,c,b in nodes() if 'EditText' in c][0]; sh(f'input tap {(e[0]+e[2])//2} {(e[1]+e[3])//2}'); time.sleep(1); sh('input text Maria'); time.sleep(1); shot('02-old-form')
tap('Запази',last=True); shot('03-old-person')
tap('Предложи идеи',last=True,w=3); tap('Добави в идеите'); shot('04-old-idea'); P('старо:',texts()[:30])
sh('input keyevent 4'); time.sleep(2); sh(f'am force-stop {A}') ; time.sleep(1)
r=sp.run(['adb','install','-r','Podaratsi.apk'],capture_output=True,text=True); P(r.stdout,r.stderr)
sh('logcat -c'); sh(f'monkey -p {A} -c android.intent.category.LAUNCHER 1'); wait('Maria',60); time.sleep(2); shot('05-new-home'); t=texts(); P('ново:',t[:40])
ok('човекът е прехвърлен', any('Maria' in x for x in t)); ok('идеята е прехвърлена', any('1 идея' in x for x in t))
ok('няма срив', 'FATAL' not in sh('logcat -d -b crash'))
sh(f'am force-stop {A}'); sh(f'monkey -p {A} -c android.intent.category.LAUNCHER 1'); time.sleep(5); ok('остава след рестарт', any('Maria' in x for x in texts()))
sh(f'pm grant {A} android.permission.POST_NOTIFICATIONS')
P(sh(f'dumpsys alarm | grep -A3 {A} | head -12'))
# споделяне на снимка
sp.run(['adb','push','app/src/main/res/mipmap-xxxhdpi/ic_launcher.png','/sdcard/Pictures/p.png']); sh('am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/p.png'); sp.run(['adb','push','sample.png','/sdcard/Pictures/s.png']); sh('content call --uri content://media --method scan_volume --arg external_primary'); time.sleep(3)
q=sh('content query --uri content://media/external/images/media --projection _id:_display_name'); P(q); ids=re.findall(r'_id=(\d+)',q)
if ids: sh(f"am start -a android.intent.action.SEND -t image/png --eu android.intent.extra.STREAM content://media/external/images/media/{ids[-1]} --grant-read-uri-permission -n {A}/.MainActivity"); time.sleep(5); shot('08-share-image'); tap('Виж снимката',w=3); shot('08b-viewer'); tap('Затвори'); ok('снимката влиза в нова идея', any('Нова идея' in x for x in texts()) and any('Друга снимка' in x for x in texts())); sh('input keyevent 4'); time.sleep(2)
# напомняне
P(sp.run(['adb','root'],capture_output=True,text=True).stdout); time.sleep(5); sp.run(['adb','wait-for-device'])
P(sh(f'am broadcast -n {A}/.data.DailyReceiver')); time.sleep(4); n=sh('dumpsys notification --noredact | grep -E "android.title|android.text=" | head'); P(n); ok('идва напомняне за Коледа','Коледа' in n)
sh('cmd statusbar expand-notifications'); time.sleep(3); shot('06-notif'); tap('Коледа',w=5); shot('07-from-notif'); ok('отваря коледния списък', any('Коледен списък' in x for x in texts()))
# споделяне на линк
for i,u in enumerate(['https://www.ozone.bg/product/kolekcionersko-izdanie-harry-potter/','https://www.emag.bg/slushalki-apple-airpods/pd/DM1/','https://books.toscrape.com/catalogue/a-light-in-the-attic_1000/index.html','https://github.com/ivo831012/podaratsi']):
    sh(f"am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT '{u}' -n {A}/.MainActivity"); time.sleep(12); shot(f'09-link{i}'); P(u,[x for x in texts() if len(x)>3][-22:]); sh('input keyevent 4'); time.sleep(2)
sh(f'am force-stop {A}'); sh(f'monkey -p {A} -c android.intent.category.LAUNCHER 1'); wait('Maria'); time.sleep(2)
tap('=Maria'); shot('10-person'); tap('Добави снимка',w=3); shot('11-photo'); tap('Галерия',w=5); shot('12-picker'); P(texts()[:20])
b=[b for t,c,b in nodes() if 'Photo taken' in t or 'снимка от' in t.lower()]
if b: sh(f'input tap {(b[0][0]+b[0][2])//2} {(b[0][1]+b[0][3])//2}'); time.sleep(4); shot('13-crop'); tap('Готово'); shot('14-after'); tap('Запази',last=True); shot('15-saved')
else: P('няма снимка в избора')
sh(f'am force-stop {A}'); sh(f'monkey -p {A} -c android.intent.category.LAUNCHER 1'); wait('Maria'); time.sleep(2); shot('15b-home'); tap('=Настройки',w=3); shot('16-settings'); tap('Провери за нова версия',w=6); P(texts()[-6:])
sh(f'monkey -p {A} --pct-syskeys 0 --throttle 60 1500',200); time.sleep(2); c=sh('logcat -d -b crash'); ok('1500 случайни докосвания без срив','FATAL' not in c); P(c[:3000]); shot('17-end')

# обновяване отвътре: сборка 1 вижда по-новата v1.0.2
sp.run(['adb','uninstall',A]); P(sp.run(['adb','install','Low.apk'],capture_output=True,text=True).stdout)
sh(f'appops set {A} REQUEST_INSTALL_PACKAGES allow'); sh(f'monkey -p {A} -c android.intent.category.LAUNCHER 1'); time.sleep(8); tap('=Настройки',w=3); shot('20-banner'); tap('Нова версия',w=12); shot('21-install'); P(texts()[:20])
