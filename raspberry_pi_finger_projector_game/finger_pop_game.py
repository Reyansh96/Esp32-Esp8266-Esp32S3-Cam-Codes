#!/usr/bin/env python3
"""Finger Pop: a projector game controlled with an overhead USB webcam.

Controls
--------
C       start/restart four-corner calibration
SPACE   save the current index-fingertip position for the shown calibration dot
R       reset score and targets
Q/ESC   quit

During play, bring your thumb and index finger together over a coloured target
to pop it.  Keep the USB camera fixed above the projection surface.
"""

import argparse
import os
import random
import time

import cv2
import mediapipe as mp
import numpy as np


WINDOW_NAME = "Finger Pop"
CALIBRATION_FILE = "finger_pop_calibration.npz"
TARGET_RADIUS = 48
PINCH_THRESHOLD = 0.055  # Normalised hand size; lower is a stricter pinch.
CALIBRATION_MARGIN = 85


class FingerPopGame:
    def __init__(self, camera_index, width, height, mirrored):
        self.width, self.height = width, height
        self.mirrored = mirrored
        self.cap = cv2.VideoCapture(camera_index, cv2.CAP_V4L2)
        if not self.cap.isOpened():
            # Some webcams/backends do not accept CAP_V4L2 explicitly.
            self.cap = cv2.VideoCapture(camera_index)
        self.cap.set(cv2.CAP_PROP_FRAME_WIDTH, 1280)
        self.cap.set(cv2.CAP_PROP_FRAME_HEIGHT, 720)
        self.cap.set(cv2.CAP_PROP_FPS, 30)
        if not self.cap.isOpened():
            raise RuntimeError(
                f"Could not open USB camera {camera_index}. Try --camera 1 and run v4l2-ctl --list-devices."
            )

        self.hands = mp.solutions.hands.Hands(
            static_image_mode=False,
            max_num_hands=1,
            model_complexity=0,  # Better frame rate on Raspberry Pi 4.
            min_detection_confidence=0.60,
            min_tracking_confidence=0.55,
        )
        self.homography = self.load_calibration()
        self.calibrating = False
        self.calibration_points = []
        self.calibration_index = 0
        self.last_tip_camera = None
        self.pinch_was_closed = False
        self.score = 0
        self.best_score = 0
        self.target = None
        self.target_colour = None
        self.new_target()
        self.last_frame_time = time.monotonic()
        self.fps = 0.0

    @property
    def projector_corners(self):
        m = CALIBRATION_MARGIN
        return [(m, m), (self.width - m, m), (self.width - m, self.height - m), (m, self.height - m)]

    def load_calibration(self):
        try:
            data = np.load(CALIBRATION_FILE)
            matrix = data["homography"]
            if matrix.shape == (3, 3):
                return matrix
        except (OSError, KeyError, ValueError):
            pass
        return None

    def save_calibration(self):
        np.savez(CALIBRATION_FILE, homography=self.homography)

    def new_target(self):
        padding = TARGET_RADIUS + 25
        self.target = (
            random.randint(padding, self.width - padding),
            random.randint(padding + 80, self.height - padding),
        )
        self.target_colour = random.choice([(255, 90, 60), (40, 205, 255), (100, 230, 100), (230, 110, 255)])

    def start_calibration(self):
        self.calibrating = True
        self.calibration_points = []
        self.calibration_index = 0
        self.pinch_was_closed = False

    def capture_calibration_point(self):
        if not self.calibrating:
            return
        if self.last_tip_camera is None:
            print("No fingertip found: point your index finger at the shown dot, then press SPACE.")
            return
        self.calibration_points.append(self.last_tip_camera)
        self.calibration_index += 1
        if self.calibration_index == 4:
            src = np.float32(self.calibration_points)
            dst = np.float32(self.projector_corners)
            self.homography = cv2.getPerspectiveTransform(src, dst)
            self.save_calibration()
            self.calibrating = False
            print("Calibration saved to", os.path.abspath(CALIBRATION_FILE))

    def map_to_projector(self, camera_point):
        if self.homography is None or camera_point is None:
            return None
        point = np.array([[[camera_point[0], camera_point[1]]]], dtype=np.float32)
        mapped = cv2.perspectiveTransform(point, self.homography)[0][0]
        return int(mapped[0]), int(mapped[1])

    def process_camera_frame(self):
        ok, frame = self.cap.read()
        if not ok:
            raise RuntimeError("The USB camera stopped returning frames.")
        if self.mirrored:
            frame = cv2.flip(frame, 1)

        rgb = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
        result = self.hands.process(rgb)
        self.last_tip_camera = None
        pinch_closed = False
        if result.multi_hand_landmarks:
            landmarks = result.multi_hand_landmarks[0].landmark
            frame_h, frame_w = frame.shape[:2]
            index = landmarks[mp.solutions.hands.HandLandmark.INDEX_FINGER_TIP]
            thumb = landmarks[mp.solutions.hands.HandLandmark.THUMB_TIP]
            wrist = landmarks[mp.solutions.hands.HandLandmark.WRIST]
            middle_mcp = landmarks[mp.solutions.hands.HandLandmark.MIDDLE_FINGER_MCP]
            self.last_tip_camera = (index.x * frame_w, index.y * frame_h)
            hand_size = max(np.hypot(middle_mcp.x - wrist.x, middle_mcp.y - wrist.y), 0.01)
            pinch_distance = np.hypot(index.x - thumb.x, index.y - thumb.y) / hand_size
            pinch_closed = pinch_distance < PINCH_THRESHOLD
            cv2.circle(frame, (int(index.x * frame_w), int(index.y * frame_h)), 10, (0, 255, 255), -1)
            cv2.circle(frame, (int(thumb.x * frame_w), int(thumb.y * frame_h)), 8, (255, 255, 0), -1)
            mp.solutions.drawing_utils.draw_landmarks(frame, result.multi_hand_landmarks[0], mp.solutions.hands.HAND_CONNECTIONS)
        return frame, pinch_closed

    def draw_text(self, image, text, pos, scale=0.8, colour=(255, 255, 255), thickness=2):
        cv2.putText(image, text, pos, cv2.FONT_HERSHEY_SIMPLEX, scale, colour, thickness, cv2.LINE_AA)

    def draw_game(self, camera_preview, pinch_closed):
        canvas = np.zeros((self.height, self.width, 3), dtype=np.uint8)
        canvas[:] = (34, 23, 18)
        self.draw_text(canvas, "FINGER POP", (35, 50), 1.2, (255, 230, 120), 3)
        self.draw_text(canvas, f"Score: {self.score}   Best: {self.best_score}", (35, 88), 0.8)
        self.draw_text(canvas, "Pinch thumb + index to pop", (self.width - 420, 48), 0.55, (195, 195, 195), 1)

        if self.calibrating:
            target = self.projector_corners[self.calibration_index]
            cv2.circle(canvas, target, 34, (0, 220, 255), -1)
            cv2.circle(canvas, target, 50, (255, 255, 255), 3)
            self.draw_text(canvas, f"Calibration {self.calibration_index + 1}/4",  (35, self.height - 70), 0.9, (0, 220, 255), 2)
            self.draw_text(canvas, "Put your INDEX fingertip on this dot, then press SPACE", (35, self.height - 35), 0.55)
        elif self.homography is None:
            self.draw_text(canvas, "Press C to calibrate the projection area", (35, self.height // 2), 0.9, (0, 220, 255), 2)
        else:
            x, y = self.target
            cv2.circle(canvas, (x, y), TARGET_RADIUS + 12, tuple(c // 3 for c in self.target_colour), -1)
            cv2.circle(canvas, (x, y), TARGET_RADIUS, self.target_colour, -1)
            cv2.circle(canvas, (x, y), 11, (255, 255, 255), -1)
            pointer = self.map_to_projector(self.last_tip_camera)
            if pointer is not None:
                pointer_colour = (80, 255, 120) if pinch_closed else (255, 255, 255)
                cv2.circle(canvas, pointer, 18, pointer_colour, 3)
                cv2.line(canvas, pointer, self.target, pointer_colour, 1)
                hit = np.hypot(pointer[0] - x, pointer[1] - y) < TARGET_RADIUS
                if hit and pinch_closed and not self.pinch_was_closed:
                    self.score += 1
                    self.best_score = max(self.best_score, self.score)
                    self.new_target()

        # Small camera preview is useful for checking lighting and hand detection.
        preview_w = min(300, self.width // 4)
        preview_h = int(camera_preview.shape[0] * preview_w / camera_preview.shape[1])
        preview = cv2.resize(camera_preview, (preview_w, preview_h))
        y0 = self.height - preview_h - 20
        canvas[y0:y0 + preview_h, self.width - preview_w - 20:self.width - 20] = preview
        cv2.rectangle(canvas, (self.width - preview_w - 20, y0), (self.width - 20, y0 + preview_h), (255, 255, 255), 1)
        self.draw_text(canvas, "C calibrate  R reset  Q quit", (35, self.height - 12), 0.5, (180, 180, 180), 1)

        now = time.monotonic()
        instant_fps = 1 / max(now - self.last_frame_time, 0.001)
        self.fps = 0.90 * self.fps + 0.10 * instant_fps
        self.last_frame_time = now
        self.draw_text(canvas, f"{self.fps:.0f} FPS", (self.width - 115, 88), 0.5, (180, 180, 180), 1)
        self.pinch_was_closed = pinch_closed
        return canvas

    def run(self):
        cv2.namedWindow(WINDOW_NAME, cv2.WINDOW_NORMAL)
        cv2.setWindowProperty(WINDOW_NAME, cv2.WND_PROP_FULLSCREEN, cv2.WINDOW_FULLSCREEN)
        try:
            while True:
                preview, pinch_closed = self.process_camera_frame()
                game = self.draw_game(preview, pinch_closed)
                cv2.imshow(WINDOW_NAME, game)
                key = cv2.waitKey(1) & 0xFF
                if key in (ord("q"), 27):
                    break
                if key in (ord("c"), ord("C")):
                    self.start_calibration()
                elif key == ord(" "):
                    self.capture_calibration_point()
                elif key in (ord("r"), ord("R")):
                    self.score = 0
                    self.new_target()
        finally:
            self.hands.close()
            self.cap.release()
            cv2.destroyAllWindows()


def main():
    parser = argparse.ArgumentParser(description="Finger-controlled projector game")
    parser.add_argument("--camera", type=int, default=0, help="USB webcam index (usually 0)")
    parser.add_argument("--width", type=int, default=1280, help="Projector resolution width")
    parser.add_argument("--height", type=int, default=720, help="Projector resolution height")
    parser.add_argument("--no-mirror", action="store_true", help="Do not mirror the USB camera image")
    args = parser.parse_args()
    FingerPopGame(args.camera, args.width, args.height, not args.no_mirror).run()


if __name__ == "__main__":
    main()
