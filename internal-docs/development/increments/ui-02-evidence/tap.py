import pathlib,sys,xml.etree.ElementTree as E,re,subprocess
r=E.parse(pathlib.Path('/private/tmp/kataribe-ui02')/(sys.argv[1]+'.xml'))
n=next(n for n in r.iter('node') if (n.get('text')==sys.argv[2] or n.get('content-desc')==sys.argv[2]))
b=list(map(int,re.findall(r'\d+',n.get('bounds'))))
subprocess.run(['adb','-s','emulator-5554','shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2)],check=True)
