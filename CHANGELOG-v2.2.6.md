# Ryuza Official Script v2.2.6

## Transparent status illustrations and smoother animation

- Removed the black matte/background from all 15 status sticker illustrations and replaced the JPEG resources with transparent RGBA PNG files.
- Preserved enclosed black line art and lettering while making the outer black canvas transparent.
- Cropped excess transparent margins so the sticker artwork is larger and clearer in dialogs.
- Removed the black image frames/backgrounds from loading and result popup ImageViews.
- Replaced fade-to-empty image swaps with cross-fade transitions, reducing flicker between loading, success, error, failed, and warning illustrations.
- Slowed the frame cadence slightly and used hardware-accelerated ImageViews for smoother rendering.

## Version

- versionCode: 31
- versionName: 2.2.6
