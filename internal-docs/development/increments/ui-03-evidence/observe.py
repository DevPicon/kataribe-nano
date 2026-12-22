import hashlib,json,pathlib,re,struct,subprocess,sys,xml.etree.ElementTree as E
root=pathlib.Path('/private/tmp/kataribe-ui03');label=sys.argv[1];pkg='dev.picon.mobile.ondevice.kataribenano'
prefix=['adb','-s','emulator-5554']
def adb(*a):return subprocess.check_output(prefix+list(a))
subprocess.run([sys.executable,str(root/'capture.py'),label,*sys.argv[2:]],check=True,stdout=subprocess.DEVNULL)
xml=E.parse(root/(label+'.xml'))
pid=adb('shell','pidof',pkg).decode().strip().split()[0]
window=adb('logcat','-d','--pid='+pid,'-s','KataribeWindow').decode()
line=next((l for l in reversed(window.splitlines()) if 'features=' in l),'')
match=re.search(r'\[(\d+),(\d+),(\d+),(\d+)\].*state=(\w+)',line)
cut=list(map(int,match.groups()[:4])) if match and match[5]=='HALF_OPENED' else None
density_match=re.findall(r'density: (\d+)',adb('shell','wm','density').decode());density=int(density_match[-1])/160
checked=[];violations=[]
for n in xml.iter('node'):
 if n.get('package')!=pkg or not(n.get('text') or n.get('clickable')=='true'):continue
 b=list(map(int,re.findall(r'\d+',n.get('bounds',''))))
 if len(b)!=4 or b[2]<=b[0] or b[3]<=b[1]:continue
 checked.append({'label':(n.get('text') or n.get('content-desc') or n.get('class'))[:80],'bounds':b})
 if cut:
  vertical=cut[0]==cut[2];gap=12*density
  cross=(b[0]<cut[2]+gap and b[2]>cut[0]-gap) if vertical else (b[1]<cut[3]+gap and b[3]>cut[1]-gap)
  if cross:violations.append(checked[-1])
raw=adb('exec-out','run-as',pkg,'cat','files/kataribe_game_snapshot.json')
ime=adb('shell','dumpsys','input_method').decode()
image=(root/(label+'.png')).read_bytes()
metadata={'label':label,'pid':pid,'native_window_event':line,'excluded_fold':cut,'density':density,'font_scale':adb('shell','settings','get','system','font_scale').decode().strip(),'rotation':adb('shell','settings','get','system','user_rotation').decode().strip(),'ime_shown':'mInputShown=true' in ime,'image_size':struct.unpack('>II',image[16:24]),'capture_display':sys.argv[2] if len(sys.argv)>2 else 'screencap default physical display','snapshot_sha256':hashlib.sha256(raw).hexdigest(),'story_entries':len(json.loads(raw)['snapshot']['storyLog']),'checked_nodes':checked,'overlaps_excluded_band':violations}
(root/(label+'.json')).write_text(json.dumps(metadata,ensure_ascii=False,indent=2)+'\n')
print(label,'nodes',len(checked),'overlaps',len(violations),'IME',metadata['ime_shown'],'entries',metadata['story_entries'],'PID',pid,'image',metadata['image_size'])
if violations: print(json.dumps(violations,ensure_ascii=False))
