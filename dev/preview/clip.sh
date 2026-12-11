# One settings preview as a clip, on beside off: zsh dev/preview/clip.sh <number> <setting>  -> dev/preview/out/<number>-<setting>.mp4
cd "${0:A:h}/../../../.." || exit 1
n=${1:?} k=${2:?}
O=mods/LetItSnow/dev/preview/out
for s in $k $k-off; do
  python3 tools/ModTest/mt.py LetItSnow run 26.4 fabric --var scene=ui --var pvdense=$s --var width=1920 --var height=1080 2>&1 | grep -E 'PASS|FAIL|error:' | head -3
  mkdir -p $O/frames-$s
  i=0
  for d in tools/ModTest/.work/LetItSnow/26.4-fabric-ui-$s-1920-1080/out/frames/ui-dense-$k-*(/n); do
    cp $d/f0000.png $O/frames-$s/$(printf 'f%04d.png' $i); i=$((i+1))
  done
  ffmpeg -v error -y -framerate 60 -i $O/frames-$s/f%04d.png -vf "crop=396:298:1420:139,scale=792:596:flags=neighbor" -c:v libx264 -crf 16 -pix_fmt yuv420p $O/$s.mp4
done
ffmpeg -v error -y -i $O/$k.mp4 -i $O/$k-off.mp4 -filter_complex "[0]pad=808:596:0:0:white[a];[a][1]hstack" -c:v libx264 -crf 16 -pix_fmt yuv420p $O/$n-$k.mp4
ffmpeg -v error -y -ss 2 -i $O/$n-$k.mp4 -frames:v 1 $O/$n-$k.png
