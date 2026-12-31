import os, math, subprocess
W, H, FPS, SEC = (int(os.environ[k]) for k in ('WIDTH', 'HEIGHT', 'FPS', 'SECONDS'))
ff = subprocess.Popen([os.environ['FFMPEG'], '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS),
                       '-i', '-', '-pix_fmt', 'yuv420p', os.environ['OUT']], stdin=subprocess.PIPE)
for i in range(FPS * SEC):
    x = int((math.sin(i / FPS * 2) + 1) / 2 * (W - 200))
    row = bytearray([21, 25, 39]) * W
    box = bytearray(row)
    box[x * 3:(x + 200) * 3] = bytes([255, 200, 0]) * 200
    top = H // 2 - 100
    ff.stdin.write(bytes(row) * top + bytes(box) * 200 + bytes(row) * (H - top - 200))
ff.stdin.close()
ff.wait()
