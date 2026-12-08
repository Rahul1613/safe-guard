#!/usr/bin/env python3
"""
Generates high-converting marketing graphics for SafeGuard:
1. Instagram/LinkedIn Square Post (1080 x 1080)
2. Instagram/WhatsApp Story Banner (1080 x 1920)
3. Printable A4 Safety Poster / Pamphlet (1240 x 1754 at 150dpi)
"""

import os
from PIL import Image, ImageDraw, ImageFont

FONT_BOLD = "/System/Library/Fonts/Supplemental/Arial Bold.ttf"
FONT_REGULAR = "/System/Library/Fonts/Supplemental/Arial.ttf"
FONT_BLACK = "/System/Library/Fonts/Supplemental/Arial Black.ttf"

LOGO_PATH = "/Users/rahul/.gemini/antigravity/brain/f2dac008-eaf5-4061-863f-a1f5387143c5/.user_uploaded/media_1795948521259_12b2181c.jpg"
OUT_DIR = "/Users/rahul/Desktop/women safety device/marketing_material/graphics"

logo_img = Image.open(LOGO_PATH).convert("RGBA")

def create_ambient_glow(width, height, centers):
    glow = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    glow_draw = ImageDraw.Draw(glow)
    for cx, cy, color, max_r in centers:
        for r in range(max_r, 0, -15):
            alpha = int(45 * (1 - r / max_r))
            glow_draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(*color, alpha))
    return glow

# 1. Instagram Square Post (1080 x 1080)
def generate_square_post():
    w, h = 1080, 1080
    img = Image.new("RGBA", (w, h), (11, 15, 25, 255))
    glow = create_ambient_glow(w, h, [
        (200, 200, (220, 38, 38), 350),
        (880, 880, (59, 130, 246), 400)
    ])
    img = Image.alpha_composite(img, glow)
    draw = ImageDraw.Draw(img)

    # Top Badge
    draw.rounded_rectangle([340, 50, 740, 95], radius=22, fill=(30, 41, 59, 255), outline=(220, 38, 38, 255), width=2)
    font_badge = ImageFont.truetype(FONT_BOLD, 20)
    draw.text((540, 72), "OFFLINE PERSONAL & ROAD SAFETY", font=font_badge, fill=(248, 113, 113), anchor="mm")

    # Center Logo
    l_size = 280
    l_resized = logo_img.resize((l_size, l_size), Image.Resampling.LANCZOS)
    img.paste(l_resized, ((w - l_size) // 2, 130), l_resized)

    # Main Headline
    font_head = ImageFont.truetype(FONT_BLACK, 54)
    draw.text((540, 460), "SafeGuard", font=font_head, fill=(255, 255, 255), anchor="mm")

    font_sub = ImageFont.truetype(FONT_BOLD, 26)
    draw.text((540, 515), "Instant Emergency SOS • No Internet Needed", font=font_sub, fill=(239, 68, 68), anchor="mm")

    # Feature Grid Box
    box_y = 570
    draw.rounded_rectangle([80, box_y, w - 80, box_y + 360], radius=24, fill=(20, 27, 45, 240), outline=(51, 65, 85, 255), width=2)

    features = [
        ("🔴 Physical Volume Trigger", "Hold volume buttons for 3s while screen is locked"),
        ("🏍️ Accident Crash Detection", "Detects bike/car collisions & alerts family automatically"),
        ("📞 Fake Call Excuse", "Escape unsafe or awkward situations with a scheduled call"),
        ("🔒 Zero Cloud Data Leak", "100% on-device AES-256 encryption. No trackers or ads.")
    ]

    fy = box_y + 30
    font_ft = ImageFont.truetype(FONT_BOLD, 24)
    font_fd = ImageFont.truetype(FONT_REGULAR, 19)
    for title, desc in features:
        draw.text((120, fy), title, font=font_ft, fill=(255, 255, 255))
        draw.text((120, fy + 32), desc, font=font_fd, fill=(148, 163, 184))
        fy += 78

    # Bottom CTA
    font_cta = ImageFont.truetype(FONT_BOLD, 24)
    draw.text((540, 990), "Free to Download • Made for India • English • मराठी • हिन्दी", font=font_cta, fill=(226, 232, 240), anchor="mm")

    out_file = os.path.join(OUT_DIR, "01_Social_Media_Post_1080x1080.png")
    img.convert("RGB").save(out_file, quality=95)
    print(f"Generated: {out_file}")

# 2. Instagram / WhatsApp Story Banner (1080 x 1920)
def generate_story_banner():
    w, h = 1080, 1920
    img = Image.new("RGBA", (w, h), (11, 15, 25, 255))
    glow = create_ambient_glow(w, h, [
        (540, 400, (220, 38, 38), 500),
        (540, 1500, (59, 130, 246), 550)
    ])
    img = Image.alpha_composite(img, glow)
    draw = ImageDraw.Draw(img)

    # Top Tag
    draw.rounded_rectangle([320, 90, 760, 145], radius=24, fill=(30, 41, 59, 255), outline=(220, 38, 38, 255), width=2)
    draw.text((540, 117), "EVERY SECOND COUNTS", font=ImageFont.truetype(FONT_BOLD, 22), fill=(248, 113, 113), anchor="mm")

    # Logo
    l_size = 400
    l_resized = logo_img.resize((l_size, l_size), Image.Resampling.LANCZOS)
    img.paste(l_resized, ((w - l_size) // 2, 190), l_resized)

    # Big Headline
    draw.text((540, 640), "When You Can't Touch", font=ImageFont.truetype(FONT_BLACK, 54), fill=(255, 255, 255), anchor="mm")
    draw.text((540, 715), "Your Screen, SafeGuard Does.", font=ImageFont.truetype(FONT_BLACK, 50), fill=(239, 68, 68), anchor="mm")

    draw.text((540, 790), "The All-in-One Offline Personal & Emergency Lifesaver", font=ImageFont.truetype(FONT_REGULAR, 26), fill=(203, 213, 225), anchor="mm")

    # Feature Cards Stack
    cards = [
        ("Discreet 3-Second Volume Hold", "Activate distress alerts silently in your pocket without unlocking."),
        ("Offline Carrier SMS & Auto-Calls", "Dispatches live GPS coordinates even without internet or Wi-Fi."),
        ("Vehicle Collision & Crash Sensor", "Automatic 30s countdown on high-impact bike/car accidents."),
        ("Senior Citizen Slip & Fall Guard", "Instant family notification if hard fall is detected at home."),
        ("In Case of Emergency (ICE) Medical Profile", "Blood group & doctor contact visible on lock screen for medics.")
    ]

    cy = 870
    for title, desc in cards:
        draw.rounded_rectangle([80, cy, w - 80, cy + 130], radius=20, fill=(20, 27, 45, 240), outline=(51, 65, 85, 200), width=2)
        draw.text((120, cy + 25), title, font=ImageFont.truetype(FONT_BOLD, 26), fill=(255, 255, 255))
        draw.text((120, cy + 68), desc, font=ImageFont.truetype(FONT_REGULAR, 20), fill=(148, 163, 184))
        cy += 155

    # Bottom Swipe-up / Download Button
    btn_y = 1700
    draw.rounded_rectangle([140, btn_y, w - 140, btn_y + 110], radius=26, fill=(220, 38, 38, 255))
    draw.text((540, btn_y + 55), "DOWNLOAD FREE SAFEGUARD APK", font=ImageFont.truetype(FONT_BLACK, 28), fill=(255, 255, 255), anchor="mm")

    draw.text((540, 1850), "100% Private • No Sign-Up • Zero Ads", font=ImageFont.truetype(FONT_BOLD, 22), fill=(148, 163, 184), anchor="mm")

    out_file = os.path.join(OUT_DIR, "02_Story_WhatsApp_Status_1080x1920.png")
    img.convert("RGB").save(out_file, quality=95)
    print(f"Generated: {out_file}")

# 3. Printable A4 Safety Poster / Flyer (1240 x 1754)
def generate_printable_poster():
    w, h = 1240, 1754
    img = Image.new("RGBA", (w, h), (255, 255, 255, 255)) # Clean white printable background
    draw = ImageDraw.Draw(img)

    # Top Crimson Header Banner
    draw.rectangle([0, 0, w, 240], fill=(220, 38, 38, 255))
    draw.text((w // 2, 75), "SAFEGUARD EMERGENCY SYSTEM", font=ImageFont.truetype(FONT_BLACK, 46), fill=(255, 255, 255), anchor="mm")
    draw.text((w // 2, 145), "Personal Safety • Road Crash Protection • Medical Emergency", font=ImageFont.truetype(FONT_BOLD, 26), fill=(254, 202, 202), anchor="mm")
    draw.text((w // 2, 195), "100% Offline • No Internet Needed • Free For Public", font=ImageFont.truetype(FONT_BOLD, 22), fill=(255, 255, 255), anchor="mm")

    # Center Logo
    l_size = 280
    l_resized = logo_img.resize((l_size, l_size), Image.Resampling.LANCZOS)
    img.paste(l_resized, ((w - l_size) // 2, 280), l_resized)

    # Key Instructions Header
    draw.text((w // 2, 600), "HOW SAFEGUARD PROTECTS YOU IN AN EMERGENCY", font=ImageFont.truetype(FONT_BLACK, 34), fill=(15, 23, 42), anchor="mm")

    # 4 Educational Infographic Steps
    steps = [
        ("1. IN DANGER? (In a cab, dark street, or walking alone)",
         "Hold both volume buttons for 3 seconds while your phone is locked in your pocket.\nIt silently sends your live Google Maps coordinates to your family via carrier SMS."),
        
        ("2. BIKE OR CAR ACCIDENT?",
         "Built-in sensors detect high-speed collisions. A 30s countdown begins. If you are\nunconscious, it immediately alerts your family and dials emergency services automatically."),
        
        ("3. UNCOMFORTABLE OR BEING HARASSED?",
         "Trigger a realistic incoming phone call from 'Dad' within 15 seconds to create a discreet\nexcuse to walk away from dangerous or uncomfortable environments."),
        
        ("4. MEDICAL FIRST RESPONDER ACCESS",
         "In case of emergency, doctors can view your blood group and emergency contacts\ndirectly from the lock screen without unlocking your phone.")
    ]

    sy = 670
    for title, desc in steps:
        draw.rounded_rectangle([70, sy, w - 70, sy + 150], radius=16, fill=(241, 245, 249, 255), outline=(203, 213, 225, 255), width=2)
        # Red bar on left
        draw.rounded_rectangle([70, sy, 85, sy + 150], radius=4, fill=(220, 38, 38, 255))
        draw.text((110, sy + 25), title, font=ImageFont.truetype(FONT_BOLD, 25), fill=(220, 38, 38))
        draw.text((110, sy + 68), desc, font=ImageFont.truetype(FONT_REGULAR, 20), fill=(51, 65, 85))
        sy += 180

    # Privacy Guarantee Strip
    draw.rounded_rectangle([70, sy + 20, w - 70, sy + 130], radius=16, fill=(240, 253, 244, 255), outline=(34, 197, 94, 255), width=2)
    draw.text((w // 2, sy + 55), "100% PRIVATE & ON-DEVICE", font=ImageFont.truetype(FONT_BLACK, 24), fill=(22, 101, 52), anchor="mm")
    draw.text((w // 2, sy + 95), "No Login Required • Zero Cloud Data Leaks • Isolated from GPay & Banking Apps", font=ImageFont.truetype(FONT_BOLD, 18), fill=(21, 128, 61), anchor="mm")

    # Bottom Contact & Download Footer
    draw.rectangle([0, h - 130, w, h], fill=(15, 23, 42, 255))
    draw.text((w // 2, h - 80), "Download Free SafeGuard: Available in English, मराठी and हिन्दी", font=ImageFont.truetype(FONT_BOLD, 24), fill=(255, 255, 255), anchor="mm")
    draw.text((w // 2, h - 45), "SafeGuard Open Safety Initiative • Support: safeguard.safety.app@gmail.com", font=ImageFont.truetype(FONT_REGULAR, 18), fill=(148, 163, 184), anchor="mm")

    out_file = os.path.join(OUT_DIR, "03_Printable_A4_Safety_Poster.png")
    img.convert("RGB").save(out_file, quality=95)
    print(f"Generated: {out_file}")

if __name__ == "__main__":
    generate_square_post()
    generate_story_banner()
    generate_printable_poster()
