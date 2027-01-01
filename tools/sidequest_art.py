# Aero Client: makes the SideQuest banner (2048x370) and icon (580x470) from the pixel logo (scaled only, never changed).
import random, math
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os
SITE=os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "site") + "/"
OUT=os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "quest") + "/"
logo=Image.open(SITE+'logo.png').convert('RGBA')
font=ImageFont.truetype(SITE+'aero-pixel.ttf', 24)

def sky(W,H,seed):
    rnd=random.Random(seed)
    im=Image.new('RGB',(W,H))
    px=im.load()
    top=(5,8,13); bot=(13,30,52)
    for y in range(H):
        t=y/(H-1)
        c=tuple(int(top[i]+(bot[i]-top[i])*t) for i in range(3))
        for x in range(W): px[x,y]=c
    # soft blue glow band (aurora-like, in the Aero blue)
    glow=Image.new('L',(W,H),0); g=ImageDraw.Draw(glow)
    pts=[]
    for x in range(0,W+20,20):
        pts.append((x, H*0.42+math.sin(x/W*6.28*1.3+seed)*H*0.10))
    for i in range(len(pts)-1):
        g.line([pts[i],pts[i+1]],fill=150,width=int(H*0.16))
    glow=glow.filter(ImageFilter.GaussianBlur(H*0.09))
    blue=Image.new('RGB',(W,H),(43,143,208))
    im=Image.composite(blue,im,glow.point(lambda v:int(v*0.55)))
    d=ImageDraw.Draw(im)
    # stars (small squares, pixel style)
    for _ in range(int(W*H/2600)):
        x=rnd.randrange(W); y=rnd.randrange(int(H*0.8)); s=rnd.choice([2,2,3,4])
        b=rnd.randint(140,255); d.rectangle([x,y,x+s-1,y+s-1],fill=(b,b,min(255,b+10)))
    # blocky hills along the bottom (our own simple shapes)
    bs=max(10,H//24); h=rnd.randint(3,5)
    for x in range(0,W,bs):
        h=max(2,min(7,h+rnd.choice([-1,0,0,1])))
        for k in range(h):
            y0=H-(k+1)*bs
            shade=(8,18,30) if k<h-1 else (14,32,50)
            d.rectangle([x,y0,x+bs-1,y0+bs-1],fill=shade)
    return im

def place(im, scale, cy, sub):
    L=logo.resize((logo.width*scale,logo.height*scale),Image.NEAREST)
    W,H=im.size
    # soft glow behind the logo
    sh=Image.new('L',im.size,0); sd=ImageDraw.Draw(sh)
    x=(W-L.width)//2; y=cy-L.height//2
    sd.rectangle([x-20,y-10,x+L.width+20,y+L.height+10],fill=120)
    sh=sh.filter(ImageFilter.GaussianBlur(40))
    im=Image.composite(Image.new('RGB',im.size,(5,8,13)),im,sh.point(lambda v:int(v*0.6)))
    im.paste(L,(x,y),L)
    if sub:
        d=ImageDraw.Draw(im)
        tw=d.textlength(sub,font=font)
        ty=y+L.height+14
        d.text(((W-tw)/2+2,ty+2),sub,font=font,fill=(8,30,50))
        d.text(((W-tw)/2,ty),sub,font=font,fill=(191,227,255))
    return im

b=sky(2048,370,1); b=place(b,5,160,'VR ON META QUEST 2, 3 AND 3S'); b.save(OUT+"sidequest-banner.png")
i=sky(580,470,2); i=place(i,5,205,'VR ON META QUEST'); i.save(OUT+"sidequest-icon.png")
print('ok')
