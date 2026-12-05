"""Mapping between the side-view reference picture (reference image 4: the Cannibal's head seen from his left,
snout to the left) and the model's head, in Bedrock model units (z forward = -z, y up).

Two points pin it down: the front of the upper snout and the eye. The model's eye is painted where the picture
has it (72% of the way back from the snout, high on the cranium), so the picture's horn roots land on the same
parts of the skull. The picture's head is pitched about 12 degrees further nose-down than the model's rest pose;
the mapping takes that out, so the horns come out at the picture's angles relative to the skull.
"""
import math

import numpy as np

REF_SNOUT = (247.0, 572.0)      # picture px: front of the upper snout, half way up
REF_EYE = (502.0, 462.0)        # picture px: centre of the eye
MODEL_SNOUT = (-80.44, 35.9)    # model (z, y)
MODEL_EYE = (-67.5, 38.5)       # model (z, y): where the eye is painted

_d_img = np.array([REF_EYE[0] - REF_SNOUT[0], -(REF_EYE[1] - REF_SNOUT[1])])   # picture, y up
_d_mod = np.array([MODEL_EYE[0] - MODEL_SNOUT[0], MODEL_EYE[1] - MODEL_SNOUT[1]])
SCALE = np.linalg.norm(_d_img) / np.linalg.norm(_d_mod)                          # picture px per model unit
ANGLE = math.atan2(_d_mod[1], _d_mod[0]) - math.atan2(_d_img[1], _d_img[0])      # picture -> model rotation
_c, _s = math.cos(ANGLE), math.sin(ANGLE)


def ref2model(px, py):
    """Picture px -> model (z, y)."""
    v = np.array([px - REF_SNOUT[0], -(py - REF_SNOUT[1])]) / SCALE
    z = _c * v[0] - _s * v[1] + MODEL_SNOUT[0]
    y = _s * v[0] + _c * v[1] + MODEL_SNOUT[1]
    return float(z), float(y)


def model2ref(z, y):
    """Model (z, y) -> picture px."""
    v = np.array([z - MODEL_SNOUT[0], y - MODEL_SNOUT[1]])
    a = _c * v[0] + _s * v[1]
    b = -_s * v[0] + _c * v[1]
    return float(a * SCALE + REF_SNOUT[0]), float(-b * SCALE + REF_SNOUT[1])


def px2units(px):
    return px / SCALE
