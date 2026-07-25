"""Create a dependency-free PDF guide for the Raspberry Pi vision robot."""

from pathlib import Path
from textwrap import wrap


OUTPUT = Path(__file__).with_name("Raspberry_Pi_Vision_Robot_Guide.pdf")

PAGE_W, PAGE_H = 595, 842  # A4 points
LEFT, RIGHT, TOP, BOTTOM = 45, 45, 54, 48
BODY_SIZE = 9
CODE_SIZE = 6.9
LEADING = 12


def esc(value: str) -> str:
    """Escape a string for a basic PDF text object (ASCII document)."""
    return value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")


class Pdf:
    def __init__(self):
        self.pages = []
        self.ops = []
        self.y = PAGE_H - TOP
        self.page_no = 0
        self.new_page()

    def new_page(self):
        if self.ops:
            self.footer()
            self.pages.append("\n".join(self.ops))
        self.page_no += 1
        self.ops = ["0.13 0.18 0.25 rg", "BT /F1 8 Tf 45 810 Td (Autonomous Vision-Guided Robot) Tj ET"]
        self.y = PAGE_H - TOP

    def footer(self):
        self.ops.append(
            f"0.35 0.35 0.35 rg BT /F1 8 Tf 45 28 Td "
            f"(Raspberry Pi 4 + TB6612FNG + USB Camera) Tj 470 28 Td (Page {self.page_no}) Tj ET"
        )

    def ensure(self, height):
        if self.y - height < BOTTOM:
            self.new_page()

    def line(self, text="", font="F1", size=BODY_SIZE, color="0 0 0", indent=0):
        self.ensure(LEADING)
        self.ops.append(f"{color} rg BT /{font} {size} Tf {LEFT + indent} {self.y} Td ({esc(text)}) Tj ET")
        self.y -= LEADING

    def heading(self, text, level=1):
        self.ensure(24)
        size = 16 if level == 1 else 12
        self.ops.append(f"0.06 0.28 0.48 rg BT /F2 {size} Tf {LEFT} {self.y} Td ({esc(text)}) Tj ET")
        self.y -= 18 if level == 1 else 16

    def paragraph(self, text, indent=0):
        width = 92 if indent == 0 else 82
        for item in wrap(text, width=width, break_long_words=False, break_on_hyphens=False):
            self.line(item, indent=indent)
        self.y -= 3

    def bullet(self, text):
        lines = wrap(text, width=84, break_long_words=False, break_on_hyphens=False)
        self.line("- " + lines[0])
        for item in lines[1:]:
            self.line(item, indent=12)

    def code(self, text):
        for raw in text.splitlines():
            # Keep code lines inside the printable width without changing syntax.
            parts = [raw[i:i + 105] for i in range(0, max(1, len(raw)), 105)] or [""]
            for part in parts:
                self.ensure(9)
                self.ops.append(f"0.06 0.06 0.06 rg BT /F3 {CODE_SIZE} Tf {LEFT} {self.y} Td ({esc(part)}) Tj ET")
                self.y -= 8.7
        self.y -= 5

    def finish(self):
        self.footer()
        self.pages.append("\n".join(self.ops))

        objects = [
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [" + " ".join(f"{i} 0 R" for i in range(3, 3 + len(self.pages) * 2, 2)) + f"] /Count {len(self.pages)} >>",
        ]

        for page_index, stream in enumerate(self.pages):
            page_obj = 3 + page_index * 2
            content_obj = page_obj + 1
            objects.append(
                f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 {PAGE_W} {PAGE_H}] "
                f"/Resources << /Font << /F1 {3 + len(self.pages) * 2} 0 R "
                f"/F2 {4 + len(self.pages) * 2} 0 R /F3 {5 + len(self.pages) * 2} 0 R >> >> "
                f"/Contents {content_obj} 0 R >>"
            )
            objects.append(f"<< /Length {len(stream.encode('latin-1'))} >>\nstream\n{stream}\nendstream")

        objects.extend([
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>",
        ])

        data = bytearray(b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
        offsets = [0]
        for number, obj in enumerate(objects, start=1):
            offsets.append(len(data))
            data.extend(f"{number} 0 obj\n{obj}\nendobj\n".encode("latin-1"))
        xref = len(data)
        data.extend(f"xref\n0 {len(objects) + 1}\n0000000000 65535 f \n".encode("ascii"))
        for offset in offsets[1:]:
            data.extend(f"{offset:010d} 00000 n \n".encode("ascii"))
        data.extend(
            f"trailer\n<< /Size {len(objects) + 1} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode("ascii")
        )
        OUTPUT.write_bytes(data)


SCRIPT = r'''#!/usr/bin/env python3
"""Vision-guided differential-drive robot using USB camera, NVIDIA NIM, and TB6612FNG."""
import base64
import re
import time

import cv2
import requests
from gpiozero import DigitalOutputDevice, PWMOutputDevice

# Replace this value before running the robot. Do not commit a real API key.
NVIDIA_API_KEY = "PASTE_YOUR_NVIDIA_API_KEY_HERE"

# Hosted NVIDIA endpoint. For self-hosted NIM use: http://<SERVER_IP>:8000/v1/chat/completions
NIM_API_URL = ("https://ai.api.nvidia.com/v1/gr/meta/llama-3.2-11b-vision-instruct/"
               "meta/llama-3.2-11b-vision-instruct")
MODEL_NAME = "meta/llama-3.2-11b-vision-instruct"

# BCM GPIO numbers. Physical-pin mapping is documented in the wiring guide.
LEFT_IN1, LEFT_IN2, LEFT_PWM = 17, 27, 18
RIGHT_IN1, RIGHT_IN2, RIGHT_PWM = 22, 23, 13
STANDBY_PIN = 24
CAMERA_INDEX = 0
MOTOR_SPEED = 0.45
DRIVE_PULSE_SECONDS = 0.30
LOOP_DELAY_SECONDS = 0.15
MAX_IMAGE_BYTES = 180_000


class MotorController:
    """TB6612FNG driver for a differential-drive robot."""
    def __init__(self):
        self.left_in1 = DigitalOutputDevice(LEFT_IN1, initial_value=False)
        self.left_in2 = DigitalOutputDevice(LEFT_IN2, initial_value=False)
        self.left_pwm = PWMOutputDevice(LEFT_PWM, frequency=1000, initial_value=0)
        self.right_in1 = DigitalOutputDevice(RIGHT_IN1, initial_value=False)
        self.right_in2 = DigitalOutputDevice(RIGHT_IN2, initial_value=False)
        self.right_pwm = PWMOutputDevice(RIGHT_PWM, frequency=1000, initial_value=0)
        self.standby = DigitalOutputDevice(STANDBY_PIN, initial_value=True)
        self.stop()

    @staticmethod
    def set_motor(in1, in2, pwm, direction, speed):
        if direction > 0:
            in1.on(); in2.off(); pwm.value = speed
        elif direction < 0:
            in1.off(); in2.on(); pwm.value = speed
        else:
            pwm.value = 0; in1.off(); in2.off()

    def drive(self, command, speed=MOTOR_SPEED):
        self.standby.on()
        moves = {
            "FORWARD": (1, 1), "REVERSE": (-1, -1),
            "LEFT": (-1, 1), "RIGHT": (1, -1),
        }
        left, right = moves.get(command, (0, 0))
        self.set_motor(self.left_in1, self.left_in2, self.left_pwm, left, speed)
        self.set_motor(self.right_in1, self.right_in2, self.right_pwm, right, speed)

    def stop(self):
        self.set_motor(self.left_in1, self.left_in2, self.left_pwm, 0, 0)
        self.set_motor(self.right_in1, self.right_in2, self.right_pwm, 0, 0)
        self.standby.off()

    def close(self):
        self.stop()
        for pin in (self.left_in1, self.left_in2, self.left_pwm,
                    self.right_in1, self.right_in2, self.right_pwm, self.standby):
            pin.close()


def frame_to_data_url(frame):
    """Resize/compress a frame to a compact base64 JPEG data URL."""
    frame = cv2.resize(frame, (512, 384))
    for quality in (75, 65, 55, 45):
        ok, jpeg = cv2.imencode(".jpg", frame, [cv2.IMWRITE_JPEG_QUALITY, quality])
        if not ok:
            raise RuntimeError("Could not JPEG-encode camera frame.")
        if len(jpeg) <= MAX_IMAGE_BYTES:
            break
    encoded = base64.b64encode(jpeg.tobytes()).decode("ascii")
    return f"data:image/jpeg;base64,{encoded}"


def ask_nim_for_command(frame):
    image = frame_to_data_url(frame)
    prompt = (
        "You control a small indoor differential-drive robot. Inspect this front camera image "
        "for immediate obstacles, drop-offs, people, pets, walls, furniture, and clear space. "
        "Choose the safest action for only the next 0.3 seconds. Reply with exactly one word: "
        "FORWARD, REVERSE, LEFT, RIGHT, or STOP. If uncertain, reply STOP."
    )
    payload = {
        "model": MODEL_NAME,
        "messages": [{"role": "user", "content": [
            {"type": "text", "text": prompt},
            {"type": "image_url", "image_url": {"url": image}},
        ]}],
        "max_tokens": 8, "temperature": 0.0, "stream": False,
    }
    response = requests.post(
        NIM_API_URL,
        headers={"Authorization": f"Bearer {NVIDIA_API_KEY}", "Accept": "application/json",
                 "Content-Type": "application/json"},
        json=payload, timeout=(3, 12),
    )
    response.raise_for_status()
    text = response.json()["choices"][0]["message"]["content"].strip().upper()
    matches = re.findall(r"\b(FORWARD|REVERSE|LEFT|RIGHT|STOP)\b", text)
    return matches[0] if len(matches) == 1 else "STOP"


def main():
    if NVIDIA_API_KEY == "PASTE_YOUR_NVIDIA_API_KEY_HERE":
        raise RuntimeError("Set NVIDIA_API_KEY before running the script.")
    robot = MotorController()
    camera = cv2.VideoCapture(CAMERA_INDEX)
    camera.set(cv2.CAP_PROP_FRAME_WIDTH, 640)
    camera.set(cv2.CAP_PROP_FRAME_HEIGHT, 480)
    camera.set(cv2.CAP_PROP_BUFFERSIZE, 1)
    if not camera.isOpened():
        robot.close()
        raise RuntimeError("USB camera not found; check CAMERA_INDEX and its connection.")
    print("Robot started. Press Ctrl+C to stop safely.")
    try:
        while True:
            robot.stop()  # Never drive while remote AI inference is pending.
            ok, frame = camera.read()
            if not ok:
                print("Camera read failed; stopping.")
                time.sleep(1)
                continue
            try:
                command = ask_nim_for_command(frame)
            except (requests.RequestException, KeyError, ValueError) as error:
                print(f"NIM/API error: {error}; using STOP")
                command = "STOP"
            print(f"AI command: {command}")
            if command != "STOP":
                robot.drive(command)
                time.sleep(DRIVE_PULSE_SECONDS)
            robot.stop()
            time.sleep(LOOP_DELAY_SECONDS)
    except KeyboardInterrupt:
        print("Emergency stop requested.")
    finally:
        robot.stop()
        camera.release()
        robot.close()
        print("Motors disabled and GPIO released.")


if __name__ == "__main__":
    main()
'''


def build_document():
    pdf = Pdf()
    pdf.heading("Autonomous Vision-Guided Robot", 1)
    pdf.paragraph("Raspberry Pi 4 + TB6612FNG + two DC motors + USB camera + NVIDIA NIM Vision-Language Model")
    pdf.paragraph("This guide provides a safe starting point for a robot that observes a camera frame, asks a vision model for a direction, and performs a brief motor movement before observing again.")

    pdf.heading("1. Wiring Guide", 2)
    pdf.paragraph("Use a separate motor battery supply. Never power DC motors from the Raspberry Pi 5 V pin. Connect every ground together: Raspberry Pi GND, TB6612FNG GND, and the negative terminal of the motor battery.")
    pdf.line("TB6612FNG pin        Connect to", font="F2")
    for row in [
        ("VCC", "Raspberry Pi physical pin 1 (3.3 V)"),
        ("GND", "Raspberry Pi physical pin 6 (GND)"),
        ("VM", "Positive terminal of the motor battery"),
        ("STBY", "GPIO24, physical pin 18"),
        ("AIN1 / AIN2", "GPIO17 / GPIO27, physical pins 11 / 13"),
        ("PWMA", "GPIO18, physical pin 12"),
        ("BIN1 / BIN2", "GPIO22 / GPIO23, physical pins 15 / 16"),
        ("PWMB", "GPIO13, physical pin 33"),
        ("A01 / A02", "Left motor terminals"),
        ("B01 / B02", "Right motor terminals"),
        ("Motor battery -", "Common ground with Raspberry Pi and driver"),
    ]:
        pdf.line(f"{row[0]:<20} {row[1]}", font="F3", size=8)
    pdf.paragraph("GPIO names above use BCM numbering. If a motor runs in the wrong direction, swap its two motor wires or invert that motor's direction in software. For a physical emergency stop, add a switch in the motor battery positive line, or one that pulls STBY low.")

    pdf.heading("2. Environment Setup", 2)
    pdf.paragraph("On Raspberry Pi OS, install OpenCV for the USB camera, gpiozero for GPIO control, and requests for HTTPS API calls:")
    pdf.code("sudo apt update\nsudo apt install -y python3-opencv python3-gpiozero python3-requests")
    pdf.paragraph("Test that the USB camera is visible before connecting motors:")
    pdf.code('python3 -c "import cv2; c=cv2.VideoCapture(0); print(c.isOpened()); c.release()"')
    pdf.bullet("Create an NVIDIA API key in NVIDIA's API catalog, then replace the NVIDIA_API_KEY placeholder in the script. Keep this key private and out of source-control commits.")
    pdf.bullet("The script is configured for NVIDIA's hosted Llama 3.2 Vision endpoint. For a self-hosted NIM, change NIM_API_URL to http://<SERVER_IP>:8000/v1/chat/completions and set MODEL_NAME to the ID returned by /v1/models.")

    pdf.heading("3. Complete Python Script", 2)
    pdf.paragraph("Save the following as vision_robot.py on the Raspberry Pi. It sends a compressed JPEG camera image to the VLM, accepts only one of five exact commands, and stops after every brief movement pulse.")
    pdf.code(SCRIPT)
    pdf.paragraph("Run the robot with: python3 vision_robot.py")

    pdf.heading("4. Safety and Failsafes", 2)
    pdf.bullet("Do not let motors run while the model is thinking. This script calls robot.stop() before every remote request and only moves for DRIVE_PULSE_SECONDS after a valid reply.")
    pdf.bullet("Network errors, malformed API replies, camera failures, and Ctrl+C resolve to STOP. The API request also has separate 3-second connect and 12-second read timeouts.")
    pdf.bullet("Start with MOTOR_SPEED at 0.45 or lower. Test with wheels raised before letting the robot drive on the floor.")
    pdf.bullet("A VLM is not a collision-protection system. Add ultrasonic/ToF sensors, bump switches, and a hard emergency-stop switch before any unattended operation. Never test near stairs, people, pets, or traffic.")
    pdf.paragraph("Reference: NVIDIA documents vision requests with image_url content and its OpenAI-compatible NIM chat-completions interface at docs.api.nvidia.com and docs.nvidia.com/nim.")
    pdf.finish()


if __name__ == "__main__":
    build_document()
    print(f"Created {OUTPUT}")
