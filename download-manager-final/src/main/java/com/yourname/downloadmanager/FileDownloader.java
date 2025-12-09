package com.yourname.downloadmanager;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.concurrent.*;

public class FileDownloader {
    // ... оставляем поля и конструктор как у тебя ...

    public void download() throws Exception {
        URL u = new URL(url);
        String fileName = FileUtils.suggestFileName(u);

        long fileSize = FileUtils.getContentLength(u);
        if (fileSize <= 0) {
            singleThreadDownload(u, Paths.get(fileName));
            validateAndReport(Paths.get(fileName), -1);
            return;
        }

        if (!FileUtils.supportsRange(u)) {
            System.out.println("Server does not support Range. Using single-thread download.");
            singleThreadDownload(u, Paths.get(fileName));
            validateAndReport(Paths.get(fileName), fileSize);
            return;
        }

        long chunkSize = (long) chunkSizeMB * 1024 * 1024;
        int numberOfChunks = (int) ((fileSize + chunkSize - 1) / chunkSize);

        // initial download pass
        downloadAllChunks(u, numberOfChunks, chunkSize, fileSize);

        // verify & re-download missing/short chunks up to global attempts
        int globalAttempts = 3;
        for (int attempt = 1; attempt <= globalAttempts; attempt++) {
            boolean allOk = true;
            for (int i = 0; i < numberOfChunks; i++) {
                Path p = Paths.get("chunk_" + i + ".tmp");
                long expected = Math.min(chunkSize, fileSize - (long)i * chunkSize);
                if (!Files.exists(p) || Files.size(p) != expected) {
                    allOk = false;
                    System.out.println("Chunk " + i + " missing/short -> re-downloading (global attempt " + attempt + ")");
                    long start = i * chunkSize;
                    long end = Math.min(fileSize - 1, start + chunkSize - 1);
                    try {
                        ChunkDownloader.downloadRange(u, i, start, end, chunkProgress);
                    } catch (Exception ex) {
                        System.err.println("Re-download chunk " + i + " failed: " + ex.getMessage());
                    }
                }
            }
            if (allOk) break;
            // small pause before next global pass
            Thread.sleep(1000L * attempt);
        }

        // final check
        for (int i = 0; i < numberOfChunks; i++) {
            Path p = Paths.get("chunk_" + i + ".tmp");
            long expected = Math.min(chunkSize, fileSize - (long)i * chunkSize);
            if (!Files.exists(p) || Files.size(p) != expected) {
                throw new IOException("Missing or corrupted chunk after retries: chunk_" + i + ".tmp");
            }
        }

        // merge
        Path out = Paths.get(fileName);
        FileUtils.mergeChunks(out, numberOfChunks);
        validateAndReport(out, fileSize);
        FileUtils.cleanupChunks(numberOfChunks);
    }

    private void downloadAllChunks(URL u, int numberOfChunks, long chunkSize, long fileSize) throws InterruptedException {
        ExecutorService chunkPool = Executors.newFixedThreadPool(Math.min(numberOfChunks, chunkThreads));
        CountDownLatch latch = new CountDownLatch(numberOfChunks);

        for (int i = 0; i < numberOfChunks; i++) {
            long start = i * chunkSize;
            long end = Math.min(fileSize - 1, start + chunkSize - 1);
            int idx = i;
            chunkProgress.put(idx, 0L);

            chunkPool.submit(() -> {
                try {
                    ChunkDownloader.downloadRange(u, idx, start, end, chunkProgress);
                } catch (Exception ex) {
                    System.err.println("Chunk " + idx + " failed in initial pass: " + ex.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        // progress reporter optional...
        latch.await();
        chunkPool.shutdown();
        chunkPool.awaitTermination(1, TimeUnit.MINUTES);
    }

    // singleThreadDownload(), printProgress() и validateAndReport() остаются, но в validateAndReport
    // рекомендую вывод SHA-512 и сравнение с ожидаемым, если у тебя есть эталонный хеш.
}
