#!/usr/bin/env python3
"""
Generates high-resolution Play Store graphics:
1. Feature Graphic (1024 x 500)
2. Four Play Store Promo Mockup Screenshots (1080 x 2400 each):
   - 01_Instant_SOS_Physical_Trigger.png
   - 02_Offline_Live_GPS_Tracking.png
   - 03_Fake_Call_Discreet_Escape.png
   - 04_SafeWalk_Timer_Protection.png
"""

import os
import math
from PIL import Image, ImageDraw, ImageFont, ImageFilter

FONT_BOLD = "/System/Library/Fonts/Supplemental/Arial Bold.ttf"
FONT_REGULAR = "/System/Library/Fonts/Supplemental/Arial.ttf"
FONT_BLACK = "/System/Library/Fonts/Supplemental/Arial Black.ttf"

OUT_DIR = "/Users/rahul/Desktop/SafeGuard_PlayStore_Assets"
SCREENSHOTS_DIR = os.path.join(OUT_DIR, "screenshots")
os.makedirs(SCREENSHOTS_DIR, exist_ok=True)

def draw_rounded_rect(draw, box, radius, fill=None, outline=None, width=1):
    draw.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)

def draw_shield(draw, center_x, center_y, size, fill_color, border_color=None, border_width=0):
    half = size / 2
    points = [
        (center_x - half * 0.85, center_y - half * 0.9),
        (center_x + half * 0.85, center_y - half * 0.9),
        (center_x + half * 0.85, center_y + half * 0.1),
        (center_x, center_y + half * 0.95),
        (center_x - half * 0.85, center_y + half * 0.1),
    ]
    draw.polygon(points, fill=fill_color)
    if border_color and border_width > 0:
        draw.polygon(points, outline=border_color)

def generate_feature_graphic():
    width, height = 1024, 500
    img = Image.new("RGBA", (width, height), (15, 23, 42, 255)) # Dark navy background #0F172A
    draw = ImageDraw.Draw(img)

    # Gradient background glow
    glow = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    glow_draw = ImageDraw.Draw(glow)
    
    # Red accent glow on left
    for r in range(260, 0, -10):
        alpha = int(35 * (1 - r / 260))
        glow_draw.ellipse([200 - r, 250 - r, 200 + r, 250 + r], fill=(220, 38, 38, alpha))
        
    # Blue accent glow on right
    for r in range(320, 0, -15):
        alpha = int(30 * (1 - r / 320))
        glow_draw.ellipse([850 - r, 250 - r, 850 + r, 250 + r], fill=(30, 58, 138, alpha))

    img = Image.alpha_composite(img, glow)
    draw = ImageDraw.Draw(img)

    # Decorative tech grid dots
    for x in range(40, width, 50):
        for y in range(40, height, 50):
            draw.ellipse([x, y, x + 2, y + 2], fill=(255, 255, 255, 18))

    # Left: Shield Emblem Badge
    badge_x, badge_y = 170, 240
    # Outer glowing shield
    draw_shield(draw, badge_x, badge_y, 220, (220, 38, 38, 40))
    draw_shield(draw, badge_x, badge_y, 190, (185, 28, 28, 255))
    draw_shield(draw, badge_x, badge_y, 160, (239, 68, 68, 255))
    
    # Inner SOS text inside shield
    font_sos = ImageFont.truetype(FONT_BLACK, 44)
    draw.text((badge_x, badge_y - 10), "SOS", font=font_sos, fill=(255, 255, 255, 255), anchor="mm")
    
    # Sub text below shield
    font_badge_sub = ImageFont.truetype(FONT_BOLD, 14)
    draw.text((badge_x, badge_y + 40), "OFFLINE READY", font=font_badge_sub, fill=(254, 202, 202, 255), anchor="mm")

    # Center-Right: Big Branding Typography
    font_title = ImageFont.truetype(FONT_BLACK, 58)
    font_tagline = ImageFont.truetype(FONT_BOLD, 22)
    font_feature = ImageFont.truetype(FONT_REGULAR, 17)

    # App Title
    draw.text((320, 110), "SafeGuard", font=font_title, fill=(255, 255, 255, 255))
    # Red accent line
    draw.rounded_rectangle([320, 180, 480, 186], radius=3, fill=(239, 68, 68, 255))

    # Catchy Tagline
    draw.text((320, 205), "Women & Personal Emergency Safety System", font=font_tagline, fill=(248, 113, 113, 255))

    # Key Feature Pills
    features = [
        "1-Touch Physical Volume Trigger (Screen Locked)",
        "Zero Cloud Leaks: Offline Carrier SMS Dispatch",
        "Live GPS Tracking Link & Sequential Auto-Calls",
        "Fake Incoming Call & Duress PIN Protection"
    ]
    
    y_pos = 260
    for feat in features:
        # Checkmark icon circle
        draw.ellipse([320, y_pos - 2, 338, y_pos + 16], fill=(34, 197, 94, 255)) # Green circle
        draw.text((329, y_pos + 7), "v", font=ImageFont.truetype(FONT_BLACK, 11), fill=(255, 255, 255), anchor="mm")
        draw.text((350, y_pos), feat, font=font_feature, fill=(226, 232, 240, 255))
        y_pos += 34

    # Save Feature Graphic
    out_path = os.path.join(OUT_DIR, "SafeGuard_Feature_Graphic_1024x500.png")
    img.convert("RGB").save(out_path, quality=95)
    print(f"Generated Feature Graphic: {out_path}")

def create_phone_frame(draw, x, y, w, h):
    # Device Outer Body (Midnight Graphite frame)
    draw_rounded_rect(draw, [x, y, x + w, y + h], radius=44, fill=(30, 41, 59, 255), outline=(71, 85, 105, 255), width=3)
    # Screen Bezel & Screen
    bezel = 12
    sx, sy, sw, sh = x + bezel, y + bezel, w - bezel * 2, h - bezel * 2
    draw_rounded_rect(draw, [sx, sy, sx + sw, sy + sh], radius=34, fill=(15, 23, 42, 255))
    # Camera punch hole
    draw.ellipse([x + w // 2 - 10, y + 22, x + w // 2 + 10, y + 42], fill=(0, 0, 0, 255))
    return sx, sy, sw, sh

def generate_mockup_screenshot(filename, headline, subheadline, theme_color, render_screen_content_func):
    width, height = 1080, 2400
    img = Image.new("RGBA", (width, height), (15, 23, 42, 255)) # Dark navy
    draw = ImageDraw.Draw(img)

    # Ambient Top Glow in theme color
    glow = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    glow_draw = ImageDraw.Draw(glow)
    for r in range(400, 0, -20):
        alpha = int(45 * (1 - r / 400))
        glow_draw.ellipse([540 - r, 300 - r, 540 + r, 300 + r], fill=(*theme_color, alpha))
    img = Image.alpha_composite(img, glow)
    draw = ImageDraw.Draw(img)

    # Top Marketing Typography
    font_head = ImageFont.truetype(FONT_BLACK, 62)
    font_sub = ImageFont.truetype(FONT_BOLD, 30)

    # Wrap or center headline
    draw.text((540, 160), headline, font=font_head, fill=(255, 255, 255, 255), anchor="mm")
    draw.text((540, 240), subheadline, font=font_sub, fill=(*theme_color, 255), anchor="mm")

    # Render Phone Mockup
    phone_w, phone_h = 780, 1650
    phone_x, phone_y = (width - phone_w) // 2, 420
    sx, sy, sw, sh = create_phone_frame(draw, phone_x, phone_y, phone_w, phone_h)

    # Custom Screen UI Render
    render_screen_content_func(draw, sx, sy, sw, sh)

    out_path = os.path.join(SCREENSHOTS_DIR, filename)
    img.convert("RGB").save(out_path, quality=95)
    print(f"Generated Screenshot: {out_path}")

# Screen 1: Instant SOS Trigger
def screen_1_content(draw, sx, sy, sw, sh):
    # Top Status Bar
    draw.text((sx + 30, sy + 30), "09:41", font=ImageFont.truetype(FONT_BOLD, 22), fill=(255, 255, 255))
    draw.text((sx + sw - 80, sy + 30), "100%", font=ImageFont.truetype(FONT_BOLD, 22), fill=(255, 255, 255))

    # Title in phone
    draw.text((sx + sw // 2, sy + 150), "SafeGuard Emergency", font=ImageFont.truetype(FONT_BLACK, 36), fill=(255, 255, 255), anchor="mm")
    draw.text((sx + sw // 2, sy + 195), "Physical Button Trigger Active", font=ImageFont.truetype(FONT_REGULAR, 22), fill=(148, 163, 184), anchor="mm")

    # Massive Center Glowing SOS Button
    btn_cx, btn_cy = sx + sw // 2, sy + sh // 2 - 40
    # Outer rings
    draw.ellipse([btn_cx - 240, btn_cy - 240, btn_cx + 240, btn_cy + 240], fill=(239, 68, 68, 30))
    draw.ellipse([btn_cx - 200, btn_cy - 200, btn_cx + 200, btn_cy + 200], fill=(220, 38, 38, 60))
    draw.ellipse([btn_cx - 160, btn_cy - 160, btn_cx + 160, btn_cy + 160], fill=(220, 38, 38, 255))

    draw.text((btn_cx, btn_cy - 20), "HOLD 3s", font=ImageFont.truetype(FONT_BLACK, 46), fill=(255, 255, 255), anchor="mm")
    draw.text((btn_cx, btn_cy + 35), "OR VOL BUTTONS", font=ImageFont.truetype(FONT_BOLD, 22), fill=(254, 202, 202), anchor="mm")

    # Trigger Banner
    banner_y = sy + sh - 450
    draw_rounded_rect(draw, [sx + 40, banner_y, sx + sw - 40, banner_y + 140], radius=20, fill=(30, 41, 59, 255), outline=(239, 68, 68, 255), width=2)
    draw.text((sx + sw // 2, banner_y + 45), "Discreet Lock-Screen Trigger", font=ImageFont.truetype(FONT_BOLD, 24), fill=(255, 255, 255), anchor="mm")
    draw.text((sx + sw // 2, banner_y + 85), "Hold Volume Up + Down without opening phone", font=ImageFont.truetype(FONT_REGULAR, 18), fill=(148, 163, 184), anchor="mm")

    # Bottom Safeguard Status
    draw.text((sx + sw // 2, sy + sh - 150), "Guaranteed Offline Activation", font=ImageFont.truetype(FONT_BOLD, 22), fill=(34, 197, 94), anchor="mm")

# Screen 2: Offline Live GPS & Dispatch
def screen_2_content(draw, sx, sy, sw, sh):
    draw.text((sx + sw // 2, sy + 140), "Emergency Dispatch", font=ImageFont.truetype(FONT_BLACK, 36), fill=(255, 255, 255), anchor="mm")
    draw.text((sx + sw // 2, sy + 185), "Alert Dispatched via SIM Carrier", font=ImageFont.truetype(FONT_REGULAR, 22), fill=(148, 163, 184), anchor="mm")

    # Simulated Map Card
    map_y = sy + 250
    draw_rounded_rect(draw, [sx + 40, map_y, sx + sw - 40, map_y + 480], radius=24, fill=(15, 76, 129, 100), outline=(59, 130, 246), width=2)
    # Map grid lines
    for ly in range(map_y + 60, map_y + 480, 80):
        draw.line([sx + 40, ly, sx + sw - 40, ly], fill=(59, 130, 246, 50), width=1)
    for lx in range(sx + 100, sx + sw - 40, 100):
        draw.line([lx, map_y, lx, map_y + 480], fill=(59, 130, 246, 50), width=1)

    # Pin in center
    pin_x, pin_y = sx + sw // 2, map_y + 240
    draw.ellipse([pin_x - 30, pin_y - 30, pin_x + 30, pin_y + 30], fill=(239, 68, 68, 80))
    draw.ellipse([pin_x - 16, pin_y - 16, pin_x + 16, pin_y + 16], fill=(239, 68, 68, 255))
    draw.text((pin_x, pin_y + 45), "Real-Time GPS Fix (Accurate: 4m)", font=ImageFont.truetype(FONT_BOLD, 20), fill=(255, 255, 255), anchor="mm")

    # SMS Preview Bubble
    sms_y = map_y + 530
    draw_rounded_rect(draw, [sx + 40, sms_y, sx + sw - 40, sms_y + 340], radius=20, fill=(30, 41, 59, 255), outline=(34, 197, 94), width=2)
    draw.text((sx + 70, sms_y + 40), "Auto SMS Sent to 3 Contacts:", font=ImageFont.truetype(FONT_BOLD, 22), fill=(34, 197, 94))
    
    msg = "\"EMERGENCY! I need immediate help.\nMy live location is:\nhttps://maps.google.com/?q=18.5204,73.8567\nBattery: 84% | Status: Active SOS\""
    draw.text((sx + 70, sms_y + 90), msg, font=ImageFont.truetype(FONT_REGULAR, 20), fill=(241, 245, 249))

    # Sequential calls badge
    call_y = sms_y + 390
    draw_rounded_rect(draw, [sx + 40, call_y, sx + sw - 40, call_y + 110], radius=16, fill=(239, 68, 68, 200))
    draw.text((sx + sw // 2, call_y + 55), "Automated Sequential Call: Calling Mom...", font=ImageFont.truetype(FONT_BOLD, 24), fill=(255, 255, 255), anchor="mm")

# Screen 3: Fake Call Feature
def screen_3_content(draw, sx, sy, sw, sh):
    # Simulated Incoming Call Screen
    draw.text((sx + sw // 2, sy + 180), "Incoming Call...", font=ImageFont.truetype(FONT_REGULAR, 28), fill=(148, 163, 184), anchor="mm")
    draw.text((sx + sw // 2, sy + 250), "Dad", font=ImageFont.truetype(FONT_BLACK, 54), fill=(255, 255, 255), anchor="mm")
    draw.text((sx + sw // 2, sy + 310), "+91 98765 43210", font=ImageFont.truetype(FONT_REGULAR, 24), fill=(203, 213, 225), anchor="mm")

    # Big Caller Avatar
    av_x, av_y = sx + sw // 2, sy + 520
    draw.ellipse([av_x - 110, av_y - 110, av_x + 110, av_y + 110], fill=(51, 65, 85, 255), outline=(100, 116, 139), width=3)
    draw.text((av_x, av_y), "D", font=ImageFont.truetype(FONT_BLACK, 90), fill=(255, 255, 255), anchor="mm")

    # Purpose Card
    card_y = sy + 760
    draw_rounded_rect(draw, [sx + 40, card_y, sx + sw - 40, card_y + 240], radius=20, fill=(30, 41, 59, 255), outline=(59, 130, 246), width=2)
    draw.text((sx + sw // 2, card_y + 50), "Discreet Excuse Mechanism", font=ImageFont.truetype(FONT_BOLD, 26), fill=(255, 255, 255), anchor="mm")
    desc = "Schedule a realistic incoming call in 15s,\n30s, or 1m to walk away safely from\nuncomfortable or unsafe situations."
    draw.text((sx + sw // 2, card_y + 140), desc, font=ImageFont.truetype(FONT_REGULAR, 20), fill=(148, 163, 184), anchor="mm")

    # Answer & Decline buttons
    btn_y = sy + sh - 300
    # Decline
    draw.ellipse([sx + 150 - 55, btn_y - 55, sx + 150 + 55, btn_y + 55], fill=(239, 68, 68))
    draw.text((sx + 150, btn_y), "X", font=ImageFont.truetype(FONT_BLACK, 40), fill=(255, 255, 255), anchor="mm")
    draw.text((sx + 150, btn_y + 80), "Decline", font=ImageFont.truetype(FONT_BOLD, 20), fill=(255, 255, 255), anchor="mm")

    # Answer
    draw.ellipse([sx + sw - 150 - 55, btn_y - 55, sx + sw - 150 + 55, btn_y + 55], fill=(34, 197, 94))
    draw.text((sx + sw - 150, btn_y), "Call", font=ImageFont.truetype(FONT_BOLD, 26), fill=(255, 255, 255), anchor="mm")
    draw.text((sx + sw - 150, btn_y + 80), "Answer", font=ImageFont.truetype(FONT_BOLD, 20), fill=(255, 255, 255), anchor="mm")

# Screen 4: SafeWalk Timer
def screen_4_content(draw, sx, sy, sw, sh):
    draw.text((sx + sw // 2, sy + 140), "Safe Walk Active", font=ImageFont.truetype(FONT_BLACK, 36), fill=(255, 255, 255), anchor="mm")
    draw.text((sx + sw // 2, sy + 185), "Automatic Emergency Escalation", font=ImageFont.truetype(FONT_REGULAR, 22), fill=(148, 163, 184), anchor="mm")

    # Big Circular Timer Display
    t_cx, t_cy = sx + sw // 2, sy + 440
    draw.ellipse([t_cx - 180, t_cy - 180, t_cx + 180, t_cy + 180], fill=(30, 41, 59, 255), outline=(245, 158, 11), width=6)
    draw.text((t_cx, t_cy - 20), "14:59", font=ImageFont.truetype(FONT_BLACK, 68), fill=(255, 255, 255), anchor="mm")
    draw.text((t_cx, t_cy + 50), "REMAINING", font=ImageFont.truetype(FONT_BOLD, 20), fill=(245, 158, 11), anchor="mm")

    # Info Box
    box_y = sy + 720
    draw_rounded_rect(draw, [sx + 40, box_y, sx + sw - 40, box_y + 240], radius=20, fill=(30, 41, 59, 255), outline=(71, 85, 105), width=2)
    draw.text((sx + sw // 2, box_y + 50), "Travelling Alone At Night?", font=ImageFont.truetype(FONT_BOLD, 26), fill=(255, 255, 255), anchor="mm")
    info = "If you don't enter your safety PIN before\nthe timer expires, Level 2 sirens and SOS\nSMS will automatically trigger!"
    draw.text((sx + sw // 2, box_y + 140), info, font=ImageFont.truetype(FONT_REGULAR, 20), fill=(148, 163, 184), anchor="mm")

    # Safe Button
    safe_y = sy + sh - 350
    draw_rounded_rect(draw, [sx + 60, safe_y, sx + sw - 60, safe_y + 120], radius=24, fill=(34, 197, 94))
    draw.text((sx + sw // 2, safe_y + 60), "I'M SAFE (ENTER PIN)", font=ImageFont.truetype(FONT_BLACK, 28), fill=(255, 255, 255), anchor="mm")

    # Duress PIN note
    draw.text((sx + sw // 2, sy + sh - 150), "Includes Covert Duress PIN Protection", font=ImageFont.truetype(FONT_BOLD, 20), fill=(239, 68, 68), anchor="mm")

if __name__ == "__main__":
    print("Generating Play Store Graphic Assets...")
    generate_feature_graphic()
    
    # 4 Mockup Screenshots
    generate_mockup_screenshot(
        "01_Instant_SOS_Physical_Trigger.png",
        "Instant Offline SOS Alert",
        "Hold Volume Keys for 3s • No Screen Touch",
        (239, 68, 68), # Crimson Red
        screen_1_content
    )
    
    generate_mockup_screenshot(
        "02_Offline_Live_GPS_Tracking.png",
        "Real-Time Location Tracking",
        "Dispatched via Carrier SMS • No Data Required",
        (59, 130, 246), # Electric Blue
        screen_2_content
    )
    
    generate_mockup_screenshot(
        "03_Fake_Call_Discreet_Escape.png",
        "Fake Incoming Call",
        "Discreetly Escape Uncomfortable Situations",
        (168, 85, 247), # Violet
        screen_3_content
    )
    
    generate_mockup_screenshot(
        "04_SafeWalk_Timer_Protection.png",
        "SafeWalk Protection Timer",
        "Auto-Escalation If You Don't Check In",
        (245, 158, 11), # Amber
        screen_4_content
    )
    print("All Play Store Design Assets successfully generated!")
