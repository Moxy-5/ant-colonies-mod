"""African Spotted Hyena (Crocuta crocuta) studio-dry game audio mastering pipeline.

Processes the curated ElevenLabs SFX studio master (`references/audio/spotted_hyena/elevenlabs/hyena_elevenlabs_master.wav`)
and dry close-mic Mathevon et al. real spotted hyena giggles (`references/audio/spotted_hyena/`) into
Outputs 9 clean, zero-ambience, mono 44.1 kHz Ogg Vorbis files in `savanna/src/main/resources/assets/antcolonies/sounds/entity/`:
  - spotted_hyena_whoop_1.ogg       (1.58s) Deep warm rising dusk whoop (ElevenLabs take 1)
  - spotted_hyena_whoop_2.ogg       (1.34s) Higher eager clan-rally whoop (ElevenLabs take 2)
  - spotted_hyena_laugh_1.ogg       (2.10s) Dry real spotted hyena staccato cackle (Kombo S3+S4, noise-gated)
  - spotted_hyena_laugh_2.ogg       (2.07s) Dry real spotted hyena frenzy giggle (Ursa+Winnie S1+S5, noise-gated)
  - spotted_hyena_groan.ogg         (0.88s) Warm close-range clan greeting murmur (sculpted from dry low whoop onset)
  - spotted_hyena_growl.ogg         (1.27s) Deep menacing defensive bristle snarl-growl (ElevenLabs)
  - spotted_hyena_bite.ogg          (0.42s) Explosive lunge bark + canine jaw snap (ElevenLabs)
  - spotted_hyena_bone_crunch.ogg   (1.28s) Tactile Deadwood Flats bone cracking & splinters (ElevenLabs)
  - spotted_hyena_death.ogg         (1.05s) Falling deep carnivore death groan (ElevenLabs, timed to 1.0s clip)
  (Note: `spotted_hyena_hurt` delegates directly to vanilla `minecraft:entity.wolf.hurt` at 0.82-0.88x pitch in sounds.json.)

Note: The accidental whispered 'Hey' take at 4.38-5.20s in the raw phone recording is filtered out;
`groan` is cleanly sculpted from the warm low hyena onset (`0.36-1.08s`, pitched 0.82x) instead.

Run:
    python tools/spotted_hyena_sounds.py
Requires ffmpeg on PATH (mono libvorbis -q:a 5 so Minecraft spatializes 3D distance cleanly).
"""
import base64
import json
import os
import subprocess
import tempfile

import mod_paths

RATE = 44100
REF_DIR = os.path.join(mod_paths.PROJECT, "references", "audio", "spotted_hyena")
EL_WAV = os.path.join(REF_DIR, "elevenlabs", "hyena_elevenlabs_master.wav")
OUT_DIR = os.path.join(mod_paths.assets("savanna"), "sounds", "entity")
GIGGLE = {
    i: os.path.join(REF_DIR, f"Giggling_call_of_a_spotted_hyena_(Crocuta_crocuta)_-_1472-6785-10-9-S{i}.oga")
    for i in range(1, 9)
}


def _ffmpeg(args):
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", *args], check=True)


def _ffprobe_dur(path):
    res = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path],
        capture_output=True, text=True, check=True,
    )
    return float(res.stdout.strip())


def _slice_master(out_ogg, ss, dur, af_extra="", fade_in=0.02, fade_out=0.10, target_i=-15.5, out_dur=None):
    """Extract, clean, fade, loudness-normalize, and encode a crisp mono OGG slice."""
    eff_dur = out_dur if out_dur is not None else dur
    fo_st = max(0.0, eff_dur - fade_out)
    chain = [
        "highpass=f=55",
        af_extra,
        f"afade=t=in:st=0:d={fade_in:.3f}",
        f"afade=t=out:st={fo_st:.3f}:d={fade_out:.3f}",
        f"loudnorm=I={target_i:.1f}:TP=-1.5:LRA=9",
    ]
    af = ",".join(c for c in chain if c)
    _ffmpeg([
        "-ss", f"{ss:.3f}", "-t", f"{dur:.3f}", "-i", EL_WAV,
        "-ac", "1", "-ar", str(RATE),
        "-af", af,
        "-c:a", "libvorbis", "-q:a", "5",
        out_ogg,
    ])


def _master_dry_giggle_pair(src_a, src_b, out_ogg, gap_s=0.05):
    """Join 2 dry real spotted hyena giggle bouts with tight noise-gate so silence is dead clean."""
    with tempfile.TemporaryDirectory() as tmp:
        wa = os.path.join(tmp, "a.wav")
        wb = os.path.join(tmp, "b.wav")
        af_each = "highpass=f=130,lowpass=f=7200,afftdn=nr=14:nf=-36,agate=threshold=0.018:ratio=3:attack=6:release=85"
        _ffmpeg(["-i", src_a, "-ac", "1", "-ar", str(RATE), "-af", f"{af_each},afade=t=in:st=0:d=0.015,afade=t=out:st=0.93:d=0.08", wa])
        _ffmpeg(["-i", src_b, "-ac", "1", "-ar", str(RATE), "-af", f"{af_each},afade=t=in:st=0:d=0.015,afade=t=out:st=0.89:d=0.11", wb])
        fc = (
            f"[0:a]apad=pad_dur={gap_s:.3f}[a0];"
            f"[a0][1:a]concat=n=2:v=0:a=1[cat];"
            f"[cat]loudnorm=I=-15:TP=-1.5:LRA=9[out]"
        )
        _ffmpeg(["-i", wa, "-i", wb, "-filter_complex", fc, "-map", "[out]", "-ac", "1", "-ar", str(RATE), "-c:a", "libvorbis", "-q:a", "5", out_ogg])


def build_all():
    os.makedirs(OUT_DIR, exist_ok=True)
    plan = [
        ("spotted_hyena_whoop_1",     "Whoop 1 (Dusk Call)",   lambda p: _slice_master(p, ss=0.28, dur=1.58, fade_in=0.04, fade_out=0.16, target_i=-15.5)),
        ("spotted_hyena_whoop_2",     "Whoop 2 (Clan Rally)",  lambda p: _slice_master(p, ss=2.26, dur=1.34, fade_in=0.04, fade_out=0.22, target_i=-15.5)),
        ("spotted_hyena_laugh_1",     "Laugh 1 (Real Cackle)", lambda p: _master_dry_giggle_pair(GIGGLE[3], GIGGLE[4], p, gap_s=0.05)),
        ("spotted_hyena_laugh_2",     "Laugh 2 (Frenzy)",      lambda p: _master_dry_giggle_pair(GIGGLE[1], GIGGLE[5], p, gap_s=0.04)),
        ("spotted_hyena_groan",       "Clan Groan (Murmur)",   lambda p: _slice_master(p, ss=0.36, dur=0.72, af_extra="asetrate=44100*0.82,aresample=44100,lowpass=f=1400", fade_in=0.10, fade_out=0.28, target_i=-17.0, out_dur=0.88)),
        ("spotted_hyena_growl",       "Threat Growl",          lambda p: _slice_master(p, ss=5.35, dur=1.27, fade_in=0.03, fade_out=0.14, target_i=-15.5)),
        ("spotted_hyena_bite",        "Jaw Snap / Bite",       lambda p: _slice_master(p, ss=6.70, dur=0.42, fade_in=0.01, fade_out=0.08, target_i=-14.5)),
        ("spotted_hyena_bone_crunch", "Bone Crunch",           lambda p: _slice_master(p, ss=7.16, dur=1.28, fade_in=0.02, fade_out=0.10, target_i=-15.0)),
        ("spotted_hyena_death",       "Death Groan",           lambda p: _slice_master(p, ss=9.06, dur=1.05, fade_in=0.03, fade_out=0.16, target_i=-15.5)),
    ]

    sound_bundle = {}
    print("Mastering 9 studio-dry Spotted Hyena mono OGG files...")
    for key, label, builder in plan:
        out_ogg = os.path.join(OUT_DIR, key + ".ogg")
        builder(out_ogg)
        dur = _ffprobe_dur(out_ogg)
        raw = open(out_ogg, "rb").read()
        print(f"  wrote {os.path.relpath(out_ogg, mod_paths.PROJECT)} ({len(raw):,} bytes, {dur:.2f}s)")
        sound_bundle[key] = {
            "label": label,
            "dur": round(dur, 2),
            "uri": "data:audio/ogg;base64," + base64.b64encode(raw).decode("ascii"),
        }

    bundle_path = os.path.join(mod_paths.PROJECT, "references", "workshop", "spotted_hyena", "sounds_bundle.json")
    os.makedirs(os.path.dirname(bundle_path), exist_ok=True)
    with open(bundle_path, "w", encoding="utf-8") as f:
        json.dump(sound_bundle, f, separators=(",", ":"))
    print(f"Wrote viewer sound bundle -> {bundle_path} ({os.path.getsize(bundle_path):,} bytes)")


if __name__ == "__main__":
    build_all()
