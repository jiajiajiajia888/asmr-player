package com.longjiahao.asmrplayer;

/** Fits the original aspect ratio into a viewport, with letterboxing and no crop. */
public final class VideoFit {
    private VideoFit(){}
    public record Size(int width,int height){}
    // Use only the unused area outside the centered video.
    static int badgeTop(int w,int h,float ratio,boolean fit,int bw,int bh,int gap){
        if(!fit||!(ratio>0)||w<bw+2*gap||h<bh+2*gap)return -1;
        int top=(int)Math.floor(h*(1d-Math.min(1f,1f/ratio))/2);
        int side=(int)Math.floor(w*(1d-Math.min(1f,ratio))/2);
        if(top>=bh+2*gap)return (top-bh)/2;
        return side>=bw+2*gap?gap:-1;
    }
    public static Size scale(int w,int h,double ratio,boolean complete){
        if(complete||w<=0||h<=0||!Double.isFinite(ratio)||ratio<=0)return fit(w,h,ratio);
        return w>h*ratio?new Size(w,(int)Math.ceil(w/ratio)):new Size((int)Math.ceil(h*ratio),h);
    }
    public static Size fit(int width,int height,double ratio){
        if(width<=0 || height<=0)return new Size(0,0);
        if(!Double.isFinite(ratio) || ratio<=0)ratio=16.0/9;
        if(width/(double)height>ratio)return new Size(Math.max(1,(int)Math.round(height*ratio)),height);
        return new Size(width,Math.max(1,(int)Math.round(width/ratio)));
    }
}
