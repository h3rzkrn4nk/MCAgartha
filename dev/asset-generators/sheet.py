import sys, glob, os
from PIL import Image, ImageDraw
def sheet(files, out, cols=12, k=4, bg=(46,40,56), pad=6, label=False):
    ims = [(f, Image.open(f).convert('RGBA')) for f in files]
    cw = max(i.width for _, i in ims)*k + pad; ch = max(i.height for _, i in ims)*k + pad + (10 if label else 0)
    rows = (len(ims)+cols-1)//cols
    S = Image.new('RGBA', (cols*cw+pad, rows*ch+pad), bg+(255,))
    d = ImageDraw.Draw(S)
    for n, (f, im) in enumerate(ims):
        x = pad + (n%cols)*cw; y = pad + (n//cols)*ch
        chk = Image.new('RGBA', (im.width*k, im.height*k), (0,0,0,0)); 
        S.alpha_composite(im.resize((im.width*k, im.height*k), Image.NEAREST), (x, y))
        if label: d.text((x, y+im.height*k+1), os.path.basename(f)[:-4][:cw//6], fill=(200,200,200,255))
    S.convert('RGB').save(out)
if __name__ == '__main__':
    pat, out, cols, k = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4])
    sheet(sorted(glob.glob(pat)), out, cols, k, label=len(sys.argv) > 5)
