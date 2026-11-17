import pathlib,subprocess,sys,xml.etree.ElementTree as ET
base=pathlib.Path('/private/tmp/kataribe-ui02');label=sys.argv[1]
def adb(*args):return subprocess.check_output(['adb','-s','emulator-5554',*args])
adb('shell','rm','-f','/sdcard/kataribe-window.xml')
result=adb('shell','uiautomator','dump','/sdcard/kataribe-window.xml')
if b'UI hierchary dumped' not in result and b'UI hierarchy dumped' not in result:
 raise RuntimeError(result.decode())
capture=adb('exec-out','screencap','-p',*(['-d',sys.argv[2]] if len(sys.argv)>2 else []))
start=capture.find(b'\x89PNG\r\n\x1a\n')
if start<0: raise RuntimeError('No PNG returned by screencap')
(base/(label+'.png')).write_bytes(capture[start:])
raw=adb('exec-out','cat','/sdcard/kataribe-window.xml');(base/(label+'.xml')).write_bytes(raw)
for n in ET.fromstring(raw).iter('node'):
 if n.get('text') or n.get('content-desc') or n.get('clickable')=='true':
  print(n.get('text') or n.get('content-desc') or n.get('class'),'bounds='+str(n.get('bounds')),'enabled='+str(n.get('enabled')),'click='+str(n.get('clickable')))
