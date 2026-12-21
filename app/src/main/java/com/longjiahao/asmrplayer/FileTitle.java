package com.longjiahao.asmrplayer;
final class FileTitle {
 static String suffix(String name){
  int dot=name.lastIndexOf('.');
  return dot>0&&dot<name.length()-1?name.substring(dot):"";
 }
 static String build(String value,String original){
  String ext=suffix(original),stem=value.trim();
  if(!ext.isEmpty()&&stem.regionMatches(true,stem.length()-ext.length(),ext,0,ext.length()))stem=stem.substring(0,stem.length()-ext.length()).trim();
  if(stem.isEmpty()||stem.startsWith(".")||stem.endsWith(".")||stem.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*"))
   throw new IllegalArgumentException("请输入有效名称，不能包含路径符号或以句点开头、结尾");
  if((stem+ext).getBytes(java.nio.charset.StandardCharsets.UTF_8).length>255)throw new IllegalArgumentException("文件名太长，请缩短");
  return stem+ext;
 }
}