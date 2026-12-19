import zipfile, json, os, sys, glob
S='/tmp/claude-0/s/862035722979/scratchpad/'
SRC='/root/.claude/uploads/42b16eb2-9395-5095-af7c-71b697248e0c/8ae48340-titans_of_the_wild-0.22.24.jar'
OUT=sys.argv[1]
N='/home/user/isk/caraxes_neck/'
rep={}
def addfile(name, path): rep[name]=open(path,'rb').read()
for d in (S+'mod/classes/', S+'mod/patched/'):
    for p in glob.glob(d+'**/*.class', recursive=True): addfile(os.path.relpath(p, d), p)
addfile('assets/caraxes/geo/caraxes_original.geo.json', N+'caraxes_new.geo.json')
addfile('assets/caraxes/textures/entity/caraxes_original.png', N+'caraxes_new.png')
addfile('assets/caraxes/textures/entity/caraxes_wing_membrane.png', N+'caraxes_wing_membrane_new.png')
for p in glob.glob(S+'snd/**/*.ogg', recursive=True):
    addfile('assets/caraxes/sounds/caraxes/'+os.path.relpath(p, S+'snd'), p)
def ev(sub, files, **kw):
    return {"subtitle": "subtitles.caraxes."+sub, "sounds": [dict({"name": "caraxes:caraxes/"+f}, **kw) for f in files]}
sounds = {
 "caraxes.idle":   ev("idle",   ["idle/rumble1","idle/rumble2","idle/chirp1","idle/chirp2"]),
 "caraxes.growl":  ev("growl",  ["growl/growl1","growl/growl2","growl/growl3"]),
 "caraxes.call":   ev("call",   ["call/wail1","call/wail2"]),
 "caraxes.sleep":  ev("sleep",  ["sleep/sleep1","sleep/sleep2"]),
 "caraxes.warn":   ev("warn",   ["warn/warn1","warn/warn2"]),
 "caraxes.roar":   ev("roar",   ["roar/roar1","roar/roar2"]),
 "caraxes.bite":   ev("bite",   ["bite/bite1","bite/bite2"]),
 "caraxes.hurt":   ev("hurt",   ["hurt/hurt1","hurt/hurt2"]),
 "caraxes.death":  ev("death",  ["death/death1"]),
 "caraxes.breath": ev("breath", ["breath/breath1"], pitch=1.25),
 "caraxes.wing":   ev("wing",   ["wing/wing1"]),
}
rep['assets/caraxes/sounds.json'] = json.dumps(sounds, indent=1).encode()
zin = zipfile.ZipFile(SRC)
lang = json.loads(zin.read('assets/caraxes/lang/en_us.json'))
lang.update({"subtitles.caraxes.idle": "Caraxes rumbles", "subtitles.caraxes.growl": "Caraxes growls",
  "subtitles.caraxes.call": "Caraxes wails", "subtitles.caraxes.sleep": "Caraxes breathes in his sleep",
  "subtitles.caraxes.warn": "Caraxes snarls", "subtitles.caraxes.roar": "Caraxes screeches",
  "subtitles.caraxes.bite": "Caraxes snaps", "subtitles.caraxes.hurt": "Caraxes shrieks in pain",
  "subtitles.caraxes.death": "Caraxes dies", "subtitles.caraxes.breath": "Caraxes breathes fire",
  "subtitles.caraxes.wing": "Caraxes's wings beat"})
rep['assets/caraxes/lang/en_us.json'] = json.dumps(lang, indent=2, ensure_ascii=False).encode()
toml = zin.read('META-INF/mods.toml').decode().replace('version="0.22.24"', 'version="0.23.0"', 1)
rep['META-INF/mods.toml'] = toml.encode()
with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as z:
    names = set()
    for info in zin.infolist():
        if info.filename in rep: z.writestr(info.filename, rep.pop(info.filename)) if info.filename not in names else None
        else: z.writestr(info, zin.read(info.filename))
        names.add(info.filename)
    for k, v in rep.items():
        if k not in names: z.writestr(k, v)
print('wrote', OUT, os.path.getsize(OUT))
