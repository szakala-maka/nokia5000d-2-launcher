"""Make monochrome type for the menu from the recovered 03.50 fonts.

Run after earlier.py. Each strip has 95 ASCII cells and a final row of
advances. Metrics and weights were compared with the booted Blue Impressions UI.
"""
from pathlib import Path
from PIL import Image, ImageFont

root = Path("app/src/main/assets/font")
faces = [("CNDS",16), ("STSB",20), ("STSB",24), ("RGLR",24),
         ("RGLR",20), ("RGLR",16), ("DIGI",19)]
sheet = Image.new("L", (32*16, (32*6+1)*len(faces)))
for index, (name,size) in enumerate(faces):
    folder = Path("build/0350/typography") if name == "CNDS" else root
    font = ImageFont.truetype(folder/(name+".ttf"), size, layout_engine=ImageFont.Layout.BASIC)
    top = index*193
    for i in range(95):
        char = chr(i+32)
        glyph, offset = font.getmask2(char,mode="1",anchor="ls")
        x, y = 3+offset[0], 24+offset[1]
        assert x>=0 and y>=0 and x+glyph.size[0]<=32 and y+glyph.size[1]<=32
        if glyph.size[1]:
            bitmap = Image.frombytes("L",glyph.size,bytes(glyph))
            sheet.paste(bitmap,(32*(i%16)+x,top+32*(i//16)+y))
        sheet.putpixel((i,top+192),round(font.getlength(char,mode="1")))
out = Image.new("RGBA",sheet.size,"white")
out.putalpha(sheet)
out.save(root/"menu.png", optimize=True)
