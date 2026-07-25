# Finger Pop: Raspberry Pi projector + USB-camera game

This project turns a Raspberry Pi 4, a USB webcam, and an HDMI projector into a finger-controlled game. A camera above the projected surface detects one hand with MediaPipe. Move your index finger over a coloured circle, then pinch your thumb and index finger together to pop it.

## Buy/prepare

- Raspberry Pi 4 (4 GB RAM or more is recommended), official 5 V / 3 A USB-C power supply, case and fan.
- 32 GB or larger microSD card and a second computer with Raspberry Pi Imager.
- **Micro-HDMI-to-HDMI cable**. Plug it into the Pi 4 port labelled **HDMI1** and the HDMI input of the projector.
- A USB UVC webcam, ideally 720p/30 fps, and a USB extension/camera stand.
- A plain white, non-glossy projection surface. A dark room makes both the projector and tracking much more reliable.

The Pi port labelled HDMI1 is `HDMI-A-2` in Raspberry Pi OS. The projector shown in the question is suitable if it accepts normal HDMI input; it still needs its own mains/USB power as required by its manual.

## Physical layout (important)

1. Project onto a table or wall. Start with a 16:9 image at **1280x720**; it is far easier for a Pi 4 than 1080p.
2. Mount the webcam above and behind the projector, aimed straight down at the whole projected rectangle. Do not put the camera in front of the projector beam.
3. Keep the camera absolutely fixed after calibration. Make sure the hand is bright and the projection surface has no strong reflections.
4. Connect the USB webcam directly to a Pi USB 3 (blue) port. Connect the projector *before* powering the Pi on.

## Install Raspberry Pi OS

1. In Raspberry Pi Imager choose **Raspberry Pi OS (64-bit) with Desktop**. Do not use Lite: this game needs a desktop window on the projector.
2. In Imager settings, set a username/password, Wi-Fi, locale, and enable SSH (optional). Write the card, insert it, connect the projector to HDMI1, USB camera, keyboard, and power.
3. Finish first boot and update:

   ```bash
   sudo apt update
   sudo apt full-upgrade -y
   sudo reboot
   ```

4. On the projected desktop, open **Raspberry Pi menu -> Preferences -> Control Centre -> Screens**. Select `HDMI-A-2`, choose **1280x720 at 60 Hz**, choose normal orientation and 1.0 scaling, then Apply. If a second screen is connected, make `HDMI-A-2` primary, or disconnect the other screen while using the game.
5. Disable screen blanking: `sudo raspi-config`, then **Display Options -> Screen Blanking -> No**, and reboot when prompted.

## Confirm the USB camera first

Install camera tools and OpenCV:

```bash
sudo apt install -y python3-opencv python3-venv python3-pip v4l-utils git
v4l2-ctl --list-devices
```

You should see a `/dev/video0` (or similar) entry. Test it:

```bash
python3 - <<'PY'
import cv2
cap = cv2.VideoCapture(0, cv2.CAP_V4L2)
print("camera opened:", cap.isOpened())
cap.release()
PY
```

If it prints `False`, try another USB port/cable and test camera number `1`. The game accepts `--camera 1`.

## Install MediaPipe and the game

Copy this `raspberry_pi_finger_projector_game` folder to the Pi (USB drive, `scp`, or Git), then run:

```bash
cd ~/raspberry_pi_finger_projector_game
python3 -m venv --system-site-packages .venv
source .venv/bin/activate
python -m pip install --upgrade pip
python -m pip install mediapipe numpy
python finger_pop_game.py --width 1280 --height 720
```

`--system-site-packages` lets the virtual environment use the Pi's apt-installed OpenCV rather than compiling it.

### If `pip install mediapipe` says "No matching distribution"

Do **not** install a random Internet wheel. As of July 2026, the current public PyPI release lists desktop Linux x86-64 wheels but no Linux ARM64 wheel, even though the MediaPipe Tasks documentation lists Raspberry Pi OS 64-bit as a supported IoT environment. Use a compatible official ARM64 build of MediaPipe (or build the official package from source) for the Pi, then verify it with:

```bash
python -c "import mediapipe as mp; print(mp.__version__)"
```

The game is deliberately written against the widely used `mp.solutions.hands` API. If you build a newer MediaPipe package that only exposes the Tasks API, use a build that retains `mp.solutions.hands`, or adapt the detector before running this game.

## First game session / calibration

1. Run the command above. The projector should show a full-screen game with a small camera preview.
2. Press **C**. A yellow dot appears at the first corner.
3. Put the tip of your index finger exactly on that projected dot. Check that the camera preview shows a yellow dot on your fingertip; then press **Space**.
4. Repeat for all four corners in the displayed order. Keep the same camera position and do not move the projector.
5. Now point at a coloured target and pinch thumb + index together once to pop it. `R` resets the score; `Q` or `Esc` exits.

Calibration saves to `finger_pop_calibration.npz` in the folder. Press `C` again any time the projector, camera, resolution, or game surface moves.

## Troubleshooting and tuning

- **Image appears on the wrong display:** unplug every other display, leave the projector on HDMI1, reboot, and run again. On a Pi 4, HDMI1 maps to `HDMI-A-2`, not `HDMI-A-1`.
- **Game opens but is not fullscreen:** click its window then press `F11`, or use the projector as the only display. Some Wayland/OpenCV combinations limit fullscreen behaviour.
- **Finger marker is opposite your movement:** start with normal mirroring. If this feels wrong after calibration, run `python finger_pop_game.py --no-mirror`, then calibrate again.
- **Slow game:** use 1280x720, close browser windows, use Pi 4 cooling, and keep the webcam at 720p/30 fps. The code uses the lighter MediaPipe hand model.
- **Pops trigger too easily/not easily enough:** change `PINCH_THRESHOLD` near the top of `finger_pop_game.py`. Smaller values require the thumb and index to be closer.
- **Pointer misses projected targets:** re-calibrate, place the webcam more perpendicular to the surface, and ensure all four corners are visible in the webcam image.

## Sources

- Raspberry Pi's current display documentation: a Pi 4 has dual micro-HDMI; the board's HDMI1 is software output `HDMI-A-2`, and 1280x720/60 can be selected from the desktop display settings: <https://www.raspberrypi.com/documentation/computers/configuration.html>
- MediaPipe's Python setup guide lists Raspberry Pi OS 64-bit and Python 3.9+ for Tasks: <https://developers.google.com/edge/mediapipe/solutions/setup_python>
- Check current MediaPipe wheel availability before installing: <https://pypi.org/project/mediapipe/>
