#!/usr/bin/env python3
"""Apply a reversible ComT-Deluxe portrait/branding patch to DroidPlay Core v0.8.14."""
from pathlib import Path
import argparse

p = argparse.ArgumentParser()
p.add_argument("engine", type=Path, help="Path to vendor/droidplay-core")
a = p.parse_args()
root = a.engine
game_start = root / "dm/android/java/org/nxnative/android/GameStart.java"
manifest = root / "dm/android/apk/AndroidManifest.game.xml"
builder = root / "dm/android/tools/build_apk.py"

for f in (game_start, manifest, builder):
    if not f.is_file():
        raise SystemExit(f"Missing required upstream file: {f}")

src = game_start.read_text(encoding="utf-8")
start = src.find("    void layout() {")
end = src.find("    TextView text(", start)
if start < 0 or end < 0:
    raise SystemExit("GameStart.layout() did not match the expected v0.8.14 source; refusing to patch.")
layout = '''    void layout() {
        getWindow().getDecorView().setBackgroundColor(0xFF090D12);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(px(22), px(28), px(22), px(24));

        TextView brand = text("COMT-DELUXE", 22, 0xFFB8F34A);
        brand.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        brand.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(brand, new LinearLayout.LayoutParams(-1, px(42)));

        TextView subtitle = text("MARIO KART 8 DELUXE  •  ANDROID", 11, 0xFF9AA7B5);
        subtitle.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(subtitle, new LinearLayout.LayoutParams(-1, px(28)));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(px(18), px(22), px(18), px(22));
        card.setBackgroundColor(0xFF151D26);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, 0, 1);
        cp.topMargin = px(22);
        cp.bottomMargin = px(18);
        col.addView(card, cp);

        Bitmap icon = BitmapFactory.decodeFile(new File(dir, "icon.jpg").getPath());
        if (icon == null) try { byte[] j = readAsset("game/icon.jpg"); icon = BitmapFactory.decodeByteArray(j, 0, j.length); } catch (Exception e) { /* no icon */ }
        if (icon != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(icon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(iv, new LinearLayout.LayoutParams(px(116), px(116)));
        }

        TextView title = text("Mario Kart 8\\nDeluxe", 27, 0xFFF3F6F8);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setPadding(0, px(18), 0, px(12));
        card.addView(title);

        status = text("Comprobando e instalando los datos del juego…", 14, 0xFF9AA7B5);
        status.setMaxWidth(px(520));
        card.addView(status, new LinearLayout.LayoutParams(-1, -2));

        choose = text("SELECCIONAR DATOS DEL JUEGO", 14, 0xFF17200A);
        choose.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        choose.setPadding(px(18), px(14), px(18), px(14));
        choose.setBackgroundColor(0xFFB8F34A);
        choose.setVisibility(View.GONE);
        choose.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            startActivityForResult(i, PICK);
        } });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = px(22);
        card.addView(choose, bp);

        TextView footer = text("PREPARACIÓN AUTOMÁTICA  •  INICIO DIRECTO", 10, 0xFF9AA7B5);
        footer.setGravity(Gravity.CENTER);
        col.addView(footer, new LinearLayout.LayoutParams(-1, px(30)));
        setContentView(col);
    }

'''
src = src[:start] + layout + src[end:]
game_start.write_text(src, encoding="utf-8")

m = manifest.read_text(encoding="utf-8")
needle = 'android:screenOrientation="sensorLandscape"'
if needle not in m:
    raise SystemExit("GameStart orientation marker missing; refusing to patch manifest.")
m = m.replace(needle, 'android:screenOrientation="portrait"', 1)
manifest.write_text(m, encoding="utf-8")

b = builder.read_text(encoding="utf-8")
needle = 'a.label or "DroidPlay"'
if needle not in b:
    raise SystemExit("APK label marker missing; refusing to patch packager.")
b = b.replace(needle, '"ComT-Deluxe"', 1)
builder.write_text(b, encoding="utf-8")

print("ComT-Deluxe branding applied: portrait startup screen, game remains landscape, single game APK label.")
