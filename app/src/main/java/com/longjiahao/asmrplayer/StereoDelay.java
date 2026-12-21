package com.longjiahao.asmrplayer;
final class StereoDelay {
 final float[][] history;
 final int rate,fade;
 int pos,active,next,remain;boolean initialized;
 StereoDelay(int rate){this.rate=rate;fade=Math.max(1,rate/50);history=new float[2][rate*3+1];}
 float read(int side,int ms){
  int n=(side==0?ms:-ms)>0?Math.min(rate*3,Math.round(Math.abs(ms)*rate/1000f)):0;
  int k=pos-n;return history[side][k<0?k+history[side].length:k];
 }
 void apply(float[] samples,int ms){
  if(!initialized){active=ms;initialized=true;}
  if(remain==0&&active!=ms){next=ms;remain=fade;}
  for(int i=0;i<2;i++){
   history[i][pos]=samples[i];
   float old=read(i,active);
   samples[i]=remain==0?old:old+(read(i,next)-old)*(1-remain/(float)fade);
  }
  if(remain>0&&--remain==0)active=next;
  if(++pos==history[0].length)pos=0;
 }
}
