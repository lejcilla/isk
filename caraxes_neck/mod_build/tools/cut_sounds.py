import numpy as np, soundfile as sf, subprocess, os, sys
from scipy.signal import butter, sosfiltfilt, resample_poly
src, out = sys.argv[1], sys.argv[2]
x, sr = sf.read(src, always_2d=True); x = x.mean(1)
def seg(a, b): return x[int(a*sr):int(b*sr)].copy()
def hp(y, f=35): return sosfiltfilt(butter(4, f, 'hp', fs=sr, output='sos'), y)
def lp(y, f): return sosfiltfilt(butter(4, f, 'lp', fs=sr, output='sos'), y)
def pitch(y, k):  # resample => pitch & tempo * k
    n = int(round(1000 / k)); return resample_poly(y, n, 1000)
def fade(y, fi=0.02, fo=0.12):
    a, b = int(fi*sr), int(fo*sr); y = y.copy()
    y[:a] *= np.linspace(0, 1, a)**2; y[-b:] *= np.linspace(1, 0, b)**2; return y
def norm(y, rms_db=-17.0, peak_db=-1.0):
    r = np.sqrt((y**2).mean()) + 1e-9; y = y * (10**(rms_db/20) / r)
    p = np.abs(y).max(); lim = 10**(peak_db/20)
    if p > lim:  # soft knee limiter
        y = np.tanh(y / lim * 0.9) * lim / np.tanh(0.9)
    return y
def save(name, y, rms_db=-17.0):
    y = norm(fade(hp(y)), rms_db)
    path = os.path.join(out, name + '.ogg'); os.makedirs(os.path.dirname(path), exist_ok=True)
    tmp = path + '.wav'; sf.write(tmp, y, sr, subtype='PCM_16')
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', tmp, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '6', path], check=True)
    os.remove(tmp); print(f'{name:18s} {len(y)/sr:5.2f}s')
X = dict(roar=(4.40, 7.45), roar_b=(7.55, 8.45), shriek=(8.45, 9.30), rumble=(9.30, 10.30),
         growl_a=(10.40, 11.45), growl_b=(11.45, 12.50), wail=(14.15, 16.40), chirp=(16.40, 18.30),
         fire=(19.40, 21.25), snarl=(21.30, 22.05), whoosh=(0.90, 2.00))
S = {k: seg(*v) for k, v in X.items()}
save('roar/roar1', S['roar'], -15)
save('roar/roar2', np.concatenate([S['roar_b'], S['wail'][:int(1.6*sr)]]), -15)
save('warn/warn1', S['growl_a'], -16)
save('warn/warn2', S['roar_b'], -16)
save('growl/growl1', S['growl_a'], -18)
save('growl/growl2', S['growl_b'], -18)
save('growl/growl3', S['shriek'], -19)
save('idle/rumble1', S['rumble'], -20)
save('idle/rumble2', pitch(S['growl_b'], 0.85), -22)
save('idle/chirp1', S['chirp'], -20)
save('idle/chirp2', S['chirp'][int(0.9*sr):], -20)
save('call/wail1', S['wail'], -17)
save('call/wail2', pitch(S['wail'], 1.08), -17)
save('hurt/hurt1', S['shriek'], -16)
save('hurt/hurt2', S['roar_b'][:int(0.7*sr)], -16)
save('death/death1', fade(pitch(np.concatenate([S['roar_b'], S['wail']]), 0.86), 0.01, 1.2), -15)
save('breath/breath1', S['fire'], -15)
save('bite/bite1', S['snarl'], -15)
save('bite/bite2', S['shriek'][:int(0.55*sr)], -15)
save('wing/wing1', S['whoosh'], -17)
save('sleep/sleep1', lp(pitch(S['rumble'], 0.78), 700), -26)
save('sleep/sleep2', lp(pitch(S['growl_b'], 0.72), 600), -27)
