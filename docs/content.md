# RM-362 05.45 content images

Run from the repository root in PowerShell with the existing Python environment and Pillow.

```powershell
.\.venv\Scripts\python.exe -B tools\content.py
```

The script reads the four `rm362__05.45.image_el_*` files in `RM-362 v.05.45 5000/`. It writes local research files under `build/content/`, overwriting its own output on repeat runs. It reads JARs as ZIP data only. It never launches a MIDlet, applies provisioning data, fetches DTDs or contacts embedded URLs.

## Finding the results

Start with [summary.json](../build/content/summary.json) for the source and sector hashes, counts, default theme, menu settings, and differences. The four subdirectories are `el_black/`, `el_blu/`, `el_gre/`, and `el_pur/`. Each contains the following.

| Path inside a variant | Contents |
| --- | --- |
| `fs/` | All 228 files and 27 directories with FAT long names, including hidden files and empty folders |
| `files.json` | FAT paths, lengths, SHA-256 hashes and dimensions for loose JPG and GIF files |
| `fs/predefgallery/predefthemes/` | Six original NTH archives and a download bookmark |
| `themes/<archive stem>/` | Every ZIP member, including the original XML descriptor and unmodified NFIM graphics |
| `themes.json` | Descriptor name, wallpaper, grid background and selection, font or color attributes, screensaver if present, member hashes and NFIM dimensions |
| `jars.json`, `icons/` | MIDlet identities, versions, vendors, entry classes, paths, hashes, member counts and original icon PNGs |
| `fs/predefgallery/predefgraphics/predefwallpapers/` | Twelve standard JPEG wallpapers. Repeat.jpg measures 242 × 322, the other eleven 240 × 320 |

## Defaults and differences

Each package marker at `fs/predefgallery/User Content Package el_*` identifies V 05.45, 11-12-08, RM-362. The independent settings file [variant_defaults.wbxml](../build/content/el_blu/fs/predefhiddenfolder/predefisasettings/variantdefaults/variant_defaults.wbxml) under each variant specifies the theme. In the 13 → 5 group, field 0 holds the complete phone path and field 1 holds the filename. Each joins an inline prefix (STR_I) to string-table entry 0 (STR_T). For example, the blue prefix ends in `Blue ` and the table supplies `Impressions.nth`. The script checks that the two values agree and that the archive exists.

| Variant | Default archive and linked descriptor | Idle wallpaper | Grid background | Grid selection |
| --- | --- | --- | --- | --- |
| el_black | [Electro equalizer.nth](../build/content/el_black/themes/Electro%20equalizer/theme.xml) | Electro_equalizer_wp.jpg | Electro_equalizer_bg.jpg | grid_menu_select_74x79.png |
| el_blu | [Blue Impressions.nth](../build/content/el_blu/themes/Blue%20Impressions/theme_descriptor.xml) | Blue_impressions_wp.jpg | Blue_impressions_bg.jpg | 74x80_mmenu_Blue.png |
| el_gre | [Green Impressions2.nth](../build/content/el_gre/themes/Green%20Impressions2/theme_descriptor.xml) | Green_impressions_wp2.jpg | Green_impressions_bg.jpg | 74x80_mmenu_Green.png |
| el_pur | [Purple Impressions2.nth](../build/content/el_pur/themes/Purple%20Impressions2/theme_descriptor.xml) | Purple-Impressions_wp2.jpg | Purple_impressions_bg.jpg | 74x80_mmenu_Purple.png |

The defaults refer to 240 × 320 wallpaper and grid images. All four images also contain the same 240 × 320 JPEG at `fs/predefhiddenfolder/predefthemeactive/Nokia_320x240.jpg`. That shared file alone cannot distinguish the configured themes. The settings describe the supplied configuration. Actual first-boot rendering was not tested.

Of 234 distinct FAT file paths, 223 have identical SHA-256 hashes across all variants. The remaining 11 comprise four package markers, one changing settings file, and six alternative theme paths. Equalizer, Lights, and Neon Grid are common to all. Black adds Electro equalizer, Tinted rhythm, and White impressions. Each other package adds all three Impressions archives from the table. There are nine unique NTH archives.

## Reading theme graphics

The three black-specific themes use `theme.xml`, with root version 1.0 and descriptor XML version 3.0. Look under `descriptor/screens/idle` for the wallpaper and under `menu-app/menu/grid-menu` for the background, selected image and fonts. Electro equalizer uses white idle lettering with a black outline and white grid lettering. The selection graphic measures 74 × 79. Its idle status background measures 240 × 46. The NFIM header of `softkey_area_240x26.png` reports 30 × 30 despite the dimensions in the filename.

The other six archives use `theme_descriptor.xml` version 2.0a. Each calls itself “New Theme”, so use filenames for identity. The key attributes are `wallpaper/@main_display_graphics`, `background/@grid_menu_bg`, `highlight/@grid`, and the attributes on `colors`. Blue uses #CCCCCC for idle and unselected grid text. Green and purple use black. Selected grid text is white in all three. Their grid selections measure 74 × 80.

The graphics in the archives carry the `NFIM0001` signature even when named .jpg, .gif or .png. Width and height are big-endian integers at offsets 8 and 12. This extractor preserves those bytes and filenames for a separate decoder. The green and purple archives also contain a Thumbs.db file each. Across all four packages, 409 extracted members comprise 379 NFIM graphics, 24 descriptors, and six Thumbs.db copies.

## Menu evidence

All four copies of [menusettings.xml](../build/content/el_blu/fs/predefhiddenfolder/predefmenus/menusettings.xml) match. Version 1.5 declares `<mainmenuview value="labelgrid"/>`. The ten entries under `gotomenu`, in order, share the `MenuUCSK:` prefix.

1. `AlarmClock`
2. `CommonInbox`
3. `Camera`
4. `Radio`
5. `bt_quick_menu`
6. `Gallery`
7. `WriteMessage`
8. `CreateEmail`
9. `VoiceMemo`
10. `MPlayer`

This proves the configured view and Go to order. The file supplies no main-menu item order, grid dimensions, initial focus or main-menu icon set. The 2.0a `menu_item` for `ams_messages` sets an application background only.

## Preloaded Java inventory

The [seven JARs and paired JADs](../build/content/el_blu/jars.json) match byte for byte across variants. Their original filenames and icon member paths are in the inventory.

| FAT folder | MIDlets and versions |
| --- | --- |
| `predefjava/predefcollections` | Converter 1.44, Download! 3.2.15, Opera Mini 4.0.15 |
| `predefjava/predefgames` | City Bloxx 1.0.25, Backgammon II 2.62, Snake III 1.0.5 |
| `predefmenuapps/predefcalc` | Calculator 2.3 |

## Extraction checks

| Variant | DCT4 records | Erase blocks | Written sectors | Allocated clusters | FAT file bytes | NTH members |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| el_black | 376 | 47 | 11,693 | 10,724 | 5,397,136 | 130 |
| el_blu | 344 | 43 | 10,799 | 9,830 | 4,939,592 | 93 |
| el_gre | 344 | 43 | 10,799 | 9,830 | 4,939,595 | 93 |
| el_pur | 344 | 43 | 10,799 | 9,830 | 4,939,597 | 93 |

- Starting at the end of the A2 header, the parser validates type 0x14 records, sequential addresses from 0x02180000, header and payload checksums, and 16 KiB payloads. Each 128 KiB block holds 252 slots with eight-byte sector tags and 512-byte data areas. Only the erased tail of the final block is skipped.
- FAT16 declares 25,792 sectors. The parser reads only the written prefix and rejects allocated chains extending beyond it. Both 101-sector FATs match. The script checks long-name order and checksums, cluster ownership and chain lengths, and accounts for every allocation.
- Reading each NTH member verifies its ZIP CRC. Every active XML image reference resolves. Each JAR passes ZIP CRC checks, agrees with its JAD on name, vendor, version and MIDlet-1, and contains its referenced entry class and icon. The JAD filename and size match the JAR.
- The script reads back written files and generates SHA-256 hashes. These checks establish internal consistency and reproducibility. Manufacturer signatures and device behavior were outside the checks.
