package com.yourname.downloadmanager;

import java.util.concurrent.*;

public class DownloadManager {
    private final ExecutorService exec;

    public DownloadManager(int maxFiles){
        exec=Executors.newFixedThreadPool(maxFiles);
    }

    public void enqueue(String url,int threads,int chunkSize){
        exec.submit(()->{
            try{
                FileDownloader fd=new FileDownloader(url,threads,chunkSize);
                fd.download();
            }catch(Exception e){e.printStackTrace();}
        });
    }

    public void awaitCompletion() throws InterruptedException {
        exec.shutdown();
        exec.awaitTermination(24,TimeUnit.HOURS);
    }

    public void shutdown(){
        exec.shutdownNow();
    }
}
