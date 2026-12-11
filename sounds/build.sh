#!/bin/bash
# Makes assets/keys from make.py: the sounds, their vibration, and the small overlay that replaces Android's long buzz.
# Needs python3 with numpy, ffmpeg with libvorbis, aapt, zipalign, apksigner. Run ../build.sh once first for the debug key.
set -e
cd "$(dirname "$0")"; O=../assets/keys; W=$(mktemp -d); cp make.py $W/; (cd $W && mkdir wav && python3 make.py >/dev/null)
rm -rf $O; mkdir -p $O; for f in $W/wav/Keys-*.wav; do n=$(basename $f .wav); n=${n#Keys-}; L=""; [ $n = ringtone -o $n = alarm ] && L="-metadata ANDROID_LOOP=true"; ffmpeg -v error -y -i $f -c:a libvorbis -q:a 6 -map_metadata -1 -metadata title="Symbol Keys" $L $O/$n.ogg; done
python3 - $W $O <<'P'
import json,sys,wave
W,O=sys.argv[1:]; v=json.load(open(W+'/vib.json'))['Keys']; w=wave.open(W+'/wav/Keys-ringtone.wav'); total=round(w.getnframes()/w.getframerate()*1000)
v['ringtone'].append([total-sum(a for a,_ in v['ringtone']),0]); w=wave.open(W+'/wav/Keys-alarm.wav'); v['alarm'].append([round(w.getnframes()/w.getframerate()*1000)-sum(a for a,_ in v['alarm']),0]); json.dump(v,open(O+'/vibration.json','w'),separators=(',',':'))
import os; R=W+'/res'; os.makedirs(R+'/values'); os.makedirs(R+'/raw'); items=''.join(f'<item>{a}</item>' for a,_ in v['notification'])
open(R+'/values/arrays.xml','w').write(f'<resources><integer-array name="config_defaultNotificationVibePattern">{items}</integer-array><integer-array name="config_notificationFallbackVibePattern">{items}</integer-array></resources>')
e=''.join(f'<waveform-entry amplitude="{b}" durationMs="{a}" />' for a,b in v['ringtone'] if a>0)
open(R+'/raw/default_ringtone_vibration_effect.ahv','w').write("<?xml version='1.0' encoding='utf-8' standalone='no' ?>\n<vibration-effect><waveform-effect><repeating>"+e+"</repeating></waveform-effect></vibration-effect>\n")
open(W+'/AndroidManifest.xml','w').write('<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dev.simvol.keys" android:versionCode="1" android:versionName="1.0"><uses-sdk android:minSdkVersion="30" android:targetSdkVersion="35"/><application android:hasCode="false" android:label="Symbol Keys vibration"/><overlay android:targetPackage="android" android:priority="10" android:isStatic="true"/></manifest>')
P
aapt package -f -M $W/AndroidManifest.xml -S $W/res -I "${RES_JAR:-${ANDROID_JAR:?set ANDROID_JAR}}" -F $W/a.apk; zipalign -f -p 4 $W/a.apk $W/b.apk
apksigner sign $KEY_EXTRA --ks "${KEYSTORE:-../tools/debug.jks}" --ks-pass "file:${KEY_PASS_FILE:-../tools/debug.pass}" --out $W/c.apk $W/b.apk; cp $W/c.apk $O/vibration.apk
rm -rf $W; ls -la $O
