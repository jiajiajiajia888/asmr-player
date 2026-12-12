package com.longjiahao.asmrplayer;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.net.*;
import java.nio.ByteBuffer;

final class LinkBackup {
 static final String HEADER="ASMR-BILI-1\n";
 static final int LIMIT=4194304;
 static byte[] encode(List<OnlineLibrary.Entry> entries)throws IOException{
  StringBuilder text=new StringBuilder(HEADER);
  for(var e:entries)if("bili".equals(e.platform())){
   text.append(e.url()).append('\t').append(URLEncoder.encode(e.title(),"UTF-8")).append('\n');
  }
  byte[] bytes=text.toString().getBytes(StandardCharsets.UTF_8);
  if(bytes.length>LIMIT)throw new IOException();
  return bytes;
 }
 static List<OnlineLibrary.Entry> decode(InputStream in)throws IOException{
  ByteArrayOutputStream buf=new ByteArrayOutputStream();
  byte[] block=new byte[8192];
  for(int n;(n=in.read(block))!=-1;){
   if(buf.size()+n>LIMIT)throw new IOException();
   buf.write(block,0,n);
  }
  String text=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(buf.toByteArray())).toString().replace("\r\n","\n");
  if(!text.startsWith(HEADER)||!text.endsWith("\n"))throw new IOException();
  List<OnlineLibrary.Entry> list=new ArrayList<>();
  for(String row:text.substring(HEADER.length()).split("\n")){
   int split=row.indexOf('\t');
   if(split<=0)throw new IOException();
   String url=row.substring(0,split);
   String name=URLDecoder.decode(row.substring(split+1),"UTF-8");
   if(!OnlineLink.parse(url).url().equals(url)||name.isBlank())throw new IOException();
   list.add(new OnlineLibrary.Entry(url,name,"bili"));
  }
  return list;
 }
}
