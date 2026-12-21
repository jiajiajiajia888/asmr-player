package com.longjiahao.asmrplayer;
final class Level {
 float gain=1,limit=1;
 void apply(float[] sample,int percent,int rate){
  float target=Math.min(300,Math.max(0,percent))*.01f;
  float step=150f/rate;
  gain+=Math.max(-step,Math.min(step,target-gain));
  float peak=Math.max(Math.abs(sample[0]),Math.abs(sample[1]))*gain;
  float ceiling=peak>1?1/peak:1;
  limit=Math.min(ceiling,limit+10f/rate);
  sample[0]*=gain*limit;sample[1]*=gain*limit;
 }
}
