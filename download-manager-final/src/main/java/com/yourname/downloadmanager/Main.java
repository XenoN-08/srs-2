package com.yourname.downloadmanager;

import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        if(args.length==0){
            System.out.println("Usage: java -cp target/download-manager.jar com.yourname.downloadmanager.Main <URL1> [...] --threads=8 --chunk-size=2 --max-files=2");
            return;
        }
        List<String> urls=new ArrayList<>();
        int chunkThreads=4, chunkSizeMB=2, maxFiles=2;

        for(String a:args){
            if(a.startsWith("--threads=")) chunkThreads=Integer.parseInt(a.split("=")[1]);
            else if(a.startsWith("--chunk-size=")) chunkSizeMB=Integer.parseInt(a.split("=")[1]);
            else if(a.startsWith("--max-files=")) maxFiles=Integer.parseInt(a.split("=")[1]);
            else urls.add(a);
        }

        DownloadManager dm=new DownloadManager(maxFiles);
        for(String u:urls) dm.enqueue(u,chunkThreads,chunkSizeMB);
        dm.awaitCompletion();
        dm.shutdown();
    }
}
