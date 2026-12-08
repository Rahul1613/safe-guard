#!/usr/bin/env python3
"""
Generates an Executive 4-Slide PowerPoint presentation for SafeGuard.
Layout: 16:9 Widescreen, Modern Dark Theme (Midnight Navy, Crimson Accents, Clean Typography).

Slide 1: Executive Title, Brand Identity & The Core Problem
Slide 2: Physical Emergency Triggers & Hardware Innovation
Slide 3: Comprehensive Personal, Road & Medical Safety Suite
Slide 4: Privacy, Architecture, Market Comparison & Next Steps
"""

import os
from pptx import Presentation
from pptx.util import Inches, Pt
from pptx.dml.color import RGBColor
from pptx.enum.text import PP_ALIGN
from pptx.enum.shapes import MSO_SHAPE

OUT_PATH = "/Users/rahul/Desktop/women safety device/marketing_material/SafeGuard_Executive_Presentation.pptx"
LOGO_PATH = "/Users/rahul/.gemini/antigravity/brain/f2dac008-eaf5-4061-863f-a1f5387143c5/.user_uploaded/media_1795948521259_12b2181c.jpg"

prs = Presentation()
prs.slide_width = Inches(13.333)
prs.slide_height = Inches(7.5)

# Color Palette
COLOR_BG = RGBColor(11, 15, 25)         # #0B0F19 Dark Midnight
COLOR_CARD = RGBColor(21, 29, 48)       # #151D30 Navy Surface
COLOR_CRIMSON = RGBColor(239, 68, 68)   # #EF4444 Primary Red
COLOR_BLUE = RGBColor(59, 130, 246)     # #3B82F6 Electric Blue
COLOR_GREEN = RGBColor(34, 197, 94)     # #22C55E Emerald Green
COLOR_WHITE = RGBColor(255, 255, 255)
COLOR_MUTED = RGBColor(148, 163, 184)   # Slate Muted Text

blank_slide_layout = prs.slide_layouts[6]

def set_slide_background(slide):
    bg_shape = slide.shapes.add_shape(MSO_SHAPE.RECTANGLE, 0, 0, Inches(13.333), Inches(7.5))
    bg_shape.fill.solid()
    bg_shape.fill.fore_color.rgb = COLOR_BG
    bg_shape.line.fill.background()
    return bg_shape

def add_header(slide, title_text, category_badge):
    # Category badge
    badge = slide.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, Inches(0.8), Inches(0.4), Inches(3.2), Inches(0.4))
    badge.fill.solid()
    badge.fill.fore_color.rgb = COLOR_CARD
    badge.line.color.rgb = COLOR_CRIMSON
    badge.line.width = Pt(1.5)
    tf_b = badge.text_frame
    tf_b.word_wrap = True
    p_b = tf_b.paragraphs[0]
    p_b.alignment = PP_ALIGN.CENTER
    r_b = p_b.add_run()
    r_b.text = category_badge.upper()
    r_b.font.size = Pt(11)
    r_b.font.bold = True
    r_b.font.color.rgb = COLOR_CRIMSON

    # Title
    title_box = slide.shapes.add_textbox(Inches(0.8), Inches(0.85), Inches(11.5), Inches(0.8))
    tf = title_box.text_frame
    tf.word_wrap = True
    p = tf.paragraphs[0]
    r = p.add_run()
    r.text = title_text
    r.font.size = Pt(28)
    r.font.bold = True
    r.font.color.rgb = COLOR_WHITE

# ==============================================================================
# SLIDE 1: Title, Vision & Problem Statement
# ==============================================================================
slide1 = prs.slides.add_slide(blank_slide_layout)
set_slide_background(slide1)

# Add Logo if available
if os.path.exists(LOGO_PATH):
    slide1.shapes.add_picture(LOGO_PATH, Inches(0.8), Inches(1.8), Inches(3.8), Inches(3.8))

# Title Block on Right
tb1 = slide1.shapes.add_textbox(Inches(5.0), Inches(1.5), Inches(7.5), Inches(4.5))
tf1 = tb1.text_frame
tf1.word_wrap = True

p1 = tf1.paragraphs[0]
r1 = p1.add_run()
r1.text = "SafeGuard"
r1.font.size = Pt(44)
r1.font.bold = True
r1.font.color.rgb = COLOR_WHITE

p2 = tf1.add_paragraph()
r2 = p2.add_run()
r2.text = "The All-in-One Offline Personal, Road & Medical Lifesaver"
r2.font.size = Pt(20)
r2.font.bold = True
r2.font.color.rgb = COLOR_CRIMSON

p_gap = tf1.add_paragraph()
p_gap.font.size = Pt(8)

p3 = tf1.add_paragraph()
r3 = p3.add_run()
r3.text = "THE PROBLEM WITH EXISTING SOLUTIONS:"
r3.font.size = Pt(13)
r3.font.bold = True
r3.font.color.rgb = COLOR_MUTED

problems = [
    "Screen Dependency: During an assault or accident, victims CANNOT unlock their phone.",
    "Internet Fragility: 90% of safety apps fail in basements, parking lots, or rural highways.",
    "Privacy Concerns: Traditional tracking apps continuously harvest & leak user location data.",
    "Fragmented Tools: Women safety, crash detection, and medical ICE apps exist separately."
]
for prob in problems:
    p_item = tf1.add_paragraph()
    r_item = p_item.add_run()
    r_item.text = "• " + prob
    r_item.font.size = Pt(13)
    r_item.font.color.rgb = COLOR_WHITE

# Footer banner
footer1 = slide1.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(0), Inches(6.5), Inches(13.333), Inches(1.0))
footer1.fill.solid()
footer1.fill.fore_color.rgb = COLOR_CARD
footer1.line.fill.background()
tf_f1 = footer1.text_frame
p_f1 = tf_f1.paragraphs[0]
p_f1.alignment = PP_ALIGN.CENTER
r_f1 = p_f1.add_run()
r_f1.text = "SafeGuard Solution: Hardware-first activation • 100% Offline Carrier SMS • Zero Cloud Leaks • English, Marathi & Hindi"
r_f1.font.size = Pt(14)
r_f1.font.bold = True
r_f1.font.color.rgb = COLOR_GREEN

# ==============================================================================
# SLIDE 2: Physical Emergency Triggers & Hardware-First Activation
# ==============================================================================
slide2 = prs.slides.add_slide(blank_slide_layout)
set_slide_background(slide2)
add_header(slide2, "Discreet Hardware Triggers: Activating Help Without Touching Screen", "Core Trigger Innovation")

col_width = Inches(3.6)
col_height = Inches(4.5)
y_pos = Inches(1.8)

trigger_cards = [
    {
        "title": "3s Volume Key Chord",
        "sub": "PRIMARY LOCK-SCREEN TRIGGER",
        "points": [
            "Hold Vol Up + Vol Down for 3 seconds while screen is locked in pocket or bag.",
            "AccessibilityService listens ONLY to hardware button click events.",
            "Pocket Mode: Sensor prevents accidental false triggers in tight pockets.",
            "Music/Call Immunity: Volume adjustments during songs or calls never trigger SOS."
        ],
        "color": COLOR_CRIMSON
    },
    {
        "title": "Headset 4-Click SOS",
        "sub": "HANDS-IN-POCKET COMMUTE",
        "points": [
            "Click Earphones/Bluetooth Play button 4 times rapidly.",
            "Discreetly sends emergency alert while phone remains zipped in backpack.",
            "Haptic confirmation: Generates two distinct vibrations in ear.",
            "Immediate audio mute prevents attacker from realizing SOS fired."
        ],
        "color": COLOR_BLUE
    },
    {
        "title": "Automated Crash Sensor",
        "sub": "VEHICLE IMPACT DETECTION",
        "points": [
            "Hardware Accelerometer & Gyroscope monitor G-Force in real-time.",
            "Detects high-speed collision (>3.8G spike + hard angular rotation).",
            "Automatic 30-second cancellation window gives user time to cancel false alarms.",
            "If unconscious: Auto-dispatches emergency coordinates to family and dials 108/112."
        ],
        "color": COLOR_GREEN
    }
]

for i, card in enumerate(trigger_cards):
    x_pos = Inches(0.8 + i * 4.0)
    box = slide2.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, x_pos, y_pos, col_width, col_height)
    box.fill.solid()
    box.fill.fore_color.rgb = COLOR_CARD
    box.line.color.rgb = card["color"]
    box.line.width = Pt(2)
    
    tf = box.text_frame
    tf.word_wrap = True
    
    p = tf.paragraphs[0]
    r = p.add_run()
    r.text = card["title"]
    r.font.size = Pt(18)
    r.font.bold = True
    r.font.color.rgb = COLOR_WHITE
    
    p_sub = tf.add_paragraph()
    r_sub = p_sub.add_run()
    r_sub.text = card["sub"]
    r_sub.font.size = Pt(10)
    r_sub.font.bold = True
    r_sub.font.color.rgb = card["color"]
    
    for pt in card["points"]:
        p_pt = tf.add_paragraph()
        r_pt = p_pt.add_run()
        r_pt.text = "• " + pt
        r_pt.font.size = Pt(12)
        r_pt.font.color.rgb = COLOR_WHITE

# ==============================================================================
# SLIDE 3: The 360° Safety Suite (Women, Road & Everyday Commute)
# ==============================================================================
slide3 = prs.slides.add_slide(blank_slide_layout)
set_slide_background(slide3)
add_header(slide3, "Comprehensive Feature Matrix: Built For Real-World High-Stakes Situations", "Multi-Threat Protection")

features_4 = [
    {
        "icon": "📞",
        "title": "Realistic Fake Incoming Call",
        "desc": "Discreetly schedule incoming call from 'Dad' in 15s or 30s. Full ringtone & authentic Android answer screen to safely excuse yourself from uncomfortable environments."
    },
    {
        "icon": "⏱️",
        "title": "SafeWalk Protection Timer",
        "desc": "Set 15 or 30-min countdown before walking dark streets. Arrive home and enter PIN to finish. If kidnapped or stopped and timer expires, Level 2 sirens & SOS auto-escalate."
    },
    {
        "icon": "🚗",
        "title": "Cab License Plate OCR Scanner",
        "desc": "Snap cab or auto license plate when boarding. Automatically extracts vehicle registration number and shares with emergency contacts via 1-tap SMS."
    },
    {
        "icon": "🩺",
        "title": "Lock-Screen Medical ICE Profile",
        "desc": "In Case of Emergency: Doctors & paramedics can view Blood Group (O+, B+), severe allergies, and emergency doctor contacts without unlocking phone."
    },
    {
        "icon": "👴",
        "title": "Elderly Slip & Fall Detection",
        "desc": "Sensors detect sudden hard fall (>2.4G) followed by stillness. Sends urgent home alert to sons/daughters even if victim cannot reach their phone."
    },
    {
        "icon": "📸",
        "title": "Decoy Gallery Trap + AES-256 Vault",
        "desc": "Attacker snatches phone and deletes photo in Gallery thinking evidence is gone. Real master photos & audio are locked in internal AES-256 vault for police FIR."
    }
]

f_width = Inches(3.7)
f_height = Inches(2.2)

for i, feat in enumerate(features_4):
    row = i // 3
    col = i % 3
    fx = Inches(0.8 + col * 4.0)
    fy = Inches(1.8 + row * 2.5)

    f_box = slide3.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, fx, fy, f_width, f_height)
    f_box.fill.solid()
    f_box.fill.fore_color.rgb = COLOR_CARD
    f_box.line.color.rgb = COLOR_MUTED
    f_box.line.width = Pt(1)

    tf = f_box.text_frame
    tf.word_wrap = True

    p = tf.paragraphs[0]
    r = p.add_run()
    r.text = feat["icon"] + " " + feat["title"]
    r.font.size = Pt(15)
    r.font.bold = True
    r.font.color.rgb = COLOR_WHITE

    p_d = tf.add_paragraph()
    r_d = p_d.add_run()
    r_d.text = feat["desc"]
    r_d.font.size = Pt(11)
    r_d.font.color.rgb = COLOR_MUTED

# ==============================================================================
# SLIDE 4: Security, Banking Isolation & Market Superiority
# ==============================================================================
slide4 = prs.slides.add_slide(blank_slide_layout)
set_slide_background(slide4)
add_header(slide4, "Privacy by Architecture & Market Superiority: Why SafeGuard Wins", "Security & Competitive Edge")

# Left Box: Security & Banking Isolation
sec_box = slide4.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, Inches(0.8), Inches(1.8), Inches(5.6), Inches(4.8))
sec_box.fill.solid()
sec_box.fill.fore_color.rgb = COLOR_CARD
sec_box.line.color.rgb = COLOR_GREEN
sec_box.line.width = Pt(2)

tf_sec = sec_box.text_frame
tf_sec.word_wrap = True

p_st = tf_sec.paragraphs[0]
r_st = p_st.add_run()
r_st.text = "100% PRIVATE & BANKING ISOLATED"
r_st.font.size = Pt(16)
r_st.font.bold = True
r_st.font.color.rgb = COLOR_GREEN

sec_items = [
    ("No Sign-Up / Zero Account Required", "Users don't provide emails, passwords or identity. Direct app usage."),
    ("Isolated from GPay & Banking Apps", "canRetrieveWindowContent is disabled. SafeGuard CANNOT read screen text or UPI PINs."),
    ("Hardware-Backed AES-256-GCM Vault", "Evidence encrypted with Android Jetpack Security MasterKey inside TEE chip."),
    ("Covert Duress PIN Defense", "Entering duress PIN visually closes app while covertly dispatching high-priority silent SOS."),
    ("Zero Cloud Leakage / No Ads", "No marketing trackers. Data stays strictly inside device private sandbox.")
]

for title, desc in sec_items:
    p_h = tf_sec.add_paragraph()
    r_h = p_h.add_run()
    r_h.text = "✔ " + title
    r_h.font.size = Pt(12)
    r_h.font.bold = True
    r_h.font.color.rgb = COLOR_WHITE

    p_b = tf_sec.add_paragraph()
    r_b = p_b.add_run()
    r_b.text = "    " + desc
    r_b.font.size = Pt(10)
    r_b.font.color.rgb = COLOR_MUTED

# Right Box: Market Comparison Table
comp_box = slide4.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, Inches(6.8), Inches(1.8), Inches(5.7), Inches(4.8))
comp_box.fill.solid()
comp_box.fill.fore_color.rgb = COLOR_CARD
comp_box.line.color.rgb = COLOR_BLUE
comp_box.line.width = Pt(2)

tf_comp = comp_box.text_frame
tf_comp.word_wrap = True

p_ct = tf_comp.paragraphs[0]
r_ct = p_ct.add_run()
r_ct.text = "COMPETITIVE ADVANTAGE OVER MARKET"
r_ct.font.size = Pt(16)
r_ct.font.bold = True
r_ct.font.color.rgb = COLOR_BLUE

comparisons = [
    ("3s Volume Pocket Trigger", "❌ Screen Touch Only", "✅ Physical Hold in Pocket"),
    ("Offline SMS Delivery", "❌ Requires 4G/WiFi", "✅ Works on 2G / No Data"),
    ("Crash & Accident Sensor", "❌ Dedicated App Only", "✅ Integrated (Motorcycle/Car)"),
    ("Attacker Decoy Trap", "❌ Non-Existent", "✅ Built-in Forensic Decoy"),
    ("Language Support", "❌ English Only", "✅ English, मराठी, हिन्दी"),
    ("Target Audience", "❌ Women-Only Niche", "✅ Women, Riders, Seniors & Families")
]

for cap, other, sg in comparisons:
    p_c = tf_comp.add_paragraph()
    r_c = p_c.add_run()
    r_c.text = cap + ":"
    r_c.font.size = Pt(11)
    r_c.font.bold = True
    r_c.font.color.rgb = COLOR_WHITE

    p_v = tf_comp.add_paragraph()
    r_v = p_v.add_run()
    r_v.text = f"   Others: {other}  |  SafeGuard: {sg}"
    r_v.font.size = Pt(10)
    r_v.font.color.rgb = COLOR_GREEN if "SafeGuard" in r_v.text else COLOR_MUTED

# Save presentation
prs.save(OUT_PATH)
print(f"Executive 4-Slide Presentation successfully generated: {OUT_PATH}")
