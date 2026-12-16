#!/usr/bin/env python3
"""
R-Media Adaptive Icon Generator
Processes R-Media.png to create Android adaptive icons for all densities.
"""

from PIL import Image, ImageFilter
import os
import math

# Android adaptive icon sizes (in pixels)
# Foreground: 108x108 dp (safe zone 66x66 dp)
# Background: 108x108 dp
# Legacy: 48x48 (mdpi), 72x72 (hdpi), 96x96 (xhdpi), 144x144 (xxhdpi), 192x192 (xxxhdpi)

DENSITIES = {
    'mdpi': 1.0,
    'hdpi': 1.5,
    'xhdpi': 2.0,
    'xxhdpi': 3.0,
    'xxxhdpi': 4.0,
}

ADAPTIVE_SIZE = 108  # dp for adaptive icons
SAFE_ZONE = 66  # dp safe zone (visible area)
LEGACY_SIZES = {
    'mdpi': 48,
    'hdpi': 72,
    'xhdpi': 96,
    'xxhdpi': 144,
    'xxxhdpi': 192,
}

def remove_white_background(img, threshold=240):
    """Remove white/near-white background and make it transparent."""
    img = img.convert("RGBA")
    data = img.getdata()
    new_data = []
    for item in data:
        # Check if pixel is white or near-white
        if item[0] >= threshold and item[1] >= threshold and item[2] >= threshold:
            new_data.append((255, 255, 255, 0))  # Transparent
        else:
            new_data.append(item)
    img.putdata(new_data)
    return img

def crop_to_content(img, padding=0):
    """Crop image to the bounding box of non-transparent pixels."""
    bbox = img.getbbox()
    if bbox:
        left, top, right, bottom = bbox
        if padding > 0:
            left = max(0, left - padding)
            top = max(0, top - padding)
            right = min(img.width, right + padding)
            bottom = min(img.height, bottom + padding)
        return img.crop((left, top, right, bottom))
    return img

def create_adaptive_foreground(source_img, size=432):  # 432 = 108dp * 4 (xxxhdpi base)
    """
    Create adaptive icon foreground (108x108 dp at xxxhdpi = 432x432 px).
    The safe zone is 66x66 dp = 264x264 px at xxxhdpi.
    """
    # Create a transparent canvas
    canvas = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    
    # Calculate safe zone in pixels
    safe_zone_px = int(SAFE_ZONE * (size / ADAPTIVE_SIZE))
    center = size // 2
    
    # Resize source to fit within safe zone (with some margin)
    max_content_size = int(safe_zone_px * 0.9)  # 90% of safe zone
    source_ratio = source_img.width / source_img.height
    
    if source_ratio > 1:
        new_width = max_content_size
        new_height = int(max_content_size / source_ratio)
    else:
        new_height = max_content_size
        new_width = int(max_content_size * source_ratio)
    
    # Ensure we don't exceed safe zone
    if new_width > safe_zone_px:
        new_width = safe_zone_px
        new_height = int(safe_zone_px / source_ratio)
    if new_height > safe_zone_px:
        new_height = safe_zone_px
        new_width = int(safe_zone_px * source_ratio)
    
    resized = source_img.resize((new_width, new_height), Image.Resampling.LANCZOS)
    
    # Center the image
    x = center - new_width // 2
    y = center - new_height // 2
    canvas.paste(resized, (x, y), resized)
    
    return canvas

def create_round_icon(source_img, size):
    """Create round icon variant."""
    # Create circular mask
    mask = Image.new('L', (size, size), 0)
    from PIL import ImageDraw
    draw = ImageDraw.Draw(mask)
    draw.ellipse((0, 0, size, size), fill=255)
    
    # Resize source to fill the circle
    resized = source_img.resize((size, size), Image.Resampling.LANCZOS)
    
    # Apply mask
    round_img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    round_img.paste(resized, (0, 0), mask)
    
    return round_img

def create_legacy_icon(source_img, size):
    """Create legacy launcher icon (square with rounded corners)."""
    # For legacy, we just resize to the target size
    # Android will apply the rounded corner mask
    resized = source_img.resize((size, size), Image.Resampling.LANCZOS)
    return resized

def main():
    input_path = r"C:\Users\Hemta\Desktop\R-Media\R-Media.png"
    output_base = r"C:\Users\Hemta\Desktop\R-Media\app\src\main\res"
    
    print(f"Loading {input_path}...")
    img = Image.open(input_path)
    print(f"Original size: {img.size}, mode: {img.mode}")
    
    # Step 1: Remove white background
    print("Removing white background...")
    img = remove_white_background(img, threshold=230)
    
    # Step 2: Crop to content
    print("Cropping to content...")
    img = crop_to_content(img, padding=10)
    print(f"Cropped size: {img.size}")
    
    # Step 3: Create adaptive foreground (base at xxxhdpi = 432x432)
    print("Creating adaptive foreground...")
    adaptive_fg = create_adaptive_foreground(img, size=432)
    
    # Step 4: Generate icons for each density
    for density, scale in DENSITIES.items():
        print(f"\nGenerating icons for {density} (scale={scale})...")
        
        # Adaptive foreground size for this density
        adaptive_size = int(ADAPTIVE_SIZE * scale)
        fg_img = adaptive_fg.resize((adaptive_size, adaptive_size), Image.Resampling.LANCZOS)
        
        # mipmap-{density} directories
        mipmap_dir = os.path.join(output_base, f"mipmap-{density}")
        os.makedirs(mipmap_dir, exist_ok=True)
        
        # Save adaptive foreground
        fg_path = os.path.join(mipmap_dir, "ic_launcher_foreground.png")
        fg_img.save(fg_path)
        print(f"  Saved: {fg_path} ({fg_img.size})")
        
        # Legacy launcher icon
        legacy_size = LEGACY_SIZES[density]
        legacy_img = create_legacy_icon(img, legacy_size)
        legacy_path = os.path.join(mipmap_dir, "ic_launcher.png")
        legacy_img.save(legacy_path)
        print(f"  Saved: {legacy_path} ({legacy_img.size})")
        
        # Round icon
        round_img = create_round_icon(img, legacy_size)
        round_path = os.path.join(mipmap_dir, "ic_launcher_round.png")
        round_img.save(round_path)
        print(f"  Saved: {round_path} ({round_img.size})")
    
    # Also create anydpi-v26 adaptive icon XML files (they reference the foreground)
    # These already exist in the project, but we ensure the foreground is correct
    
    # Create adaptive background (solid color matching the theme)
    print("\nCreating adaptive background...")
    bg_color = (0x0B, 0x0D, 0x18, 255)  # RmBg color
    for density, scale in DENSITIES.items():
        adaptive_size = int(ADAPTIVE_SIZE * scale)
        bg_img = Image.new('RGBA', (adaptive_size, adaptive_size), bg_color)
        mipmap_dir = os.path.join(output_base, f"mipmap-{density}")
        bg_path = os.path.join(mipmap_dir, "ic_launcher_background.png")
        bg_img.save(bg_path)
        print(f"  Saved: {bg_path}")
    
    print("\n✅ All icons generated successfully!")
    print("Note: The mipmap-anydpi-v26 XML files should reference these foreground/background images.")

if __name__ == "__main__":
    main()
