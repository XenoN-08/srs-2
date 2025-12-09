package com.yourname.downloadmanager;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;

public class FileUtils {

    public static long getContentLength(URL u){
        try{
            HttpURLConnection c=(HttpURLConnection)u.openConnection();
            c.setRequestMethod("HEAD");
            return c.getContentLengthLong();
        }catch(Exception e){ return -1; }
    }

    public static boolean supportsRange(URL u){
        try{
            HttpURLConnection c=(HttpURLConnection)u.openConnection();
            c.setRequestMethod("HEAD");
            String r=c.getHeaderField("Accept-Ranges");
            return r!=null && r.equals("bytes");
        }catch(Exception e){return false;}
    }

    public static String suggestFileName(URL u){
        String p=u.getPath();
        String n=p.substring(p.lastIndexOf('/')+1);
        return n.isEmpty()?"file.bin":n;
    }

    public static void mergeChunks(Path out,int total)throws IOException{
        try(OutputStream o=Files.newOutputStream(out)){
            for(int i=0;i<total;i++)
                Files.copy(Paths.get("chunk_"+i+".tmp"),o);
        }
    }

    public static void cleanupChunks(int total){
        for(int i=0;i<total;i++)
            try{Files.deleteIfExists(Paths.get("chunk_"+i+".tmp"));}catch(Exception ignored){}
    }

    public static String sha512(Path f)throws Exception{
        MessageDigest d=MessageDigest.getInstance("SHA-512");
        try(InputStream in=Files.newInputStream(f)){
            byte[]b=new byte[8192];int r;
            while((r=in.read(b))!=-1)d.update(b,0,r);
        }
        StringBuilder sb=new StringBuilder();
        for(byte x:d.digest()) sb.append(String.format("%02x",x));
        return sb.toString();
    }
}
