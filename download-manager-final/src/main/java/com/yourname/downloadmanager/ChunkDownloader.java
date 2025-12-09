package com.yourname.downloadmanager;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.concurrent.ConcurrentHashMap;

public class ChunkDownloader {

    public static void downloadRange(URL url, int idx, long start, long end,
                                     ConcurrentHashMap<Integer, Long> progress) throws Exception {

        final int maxAttempts = 5; // попыток на один чанок
        long expectedLen = end - start + 1;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("Range", "bytes=" + start + "-" + end);
                conn.setConnectTimeout(20_000);
                conn.setReadTimeout(20_000);
                conn.connect();

                int code = conn.getResponseCode();
                if (code != 206 && code != 200) {
                    throw new IOException("Bad response code: " + code);
                }

                Path tmp = Paths.get("chunk_" + idx + ".tmp");
                // write to temp file (overwrite)
                try (InputStream in = conn.getInputStream();
                     OutputStream out = Files.newOutputStream(tmp, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {

                    byte[] buf = new byte[16 * 1024];
                    int r;
                    long written = 0;
                    while ((r = in.read(buf)) != -1) {
                        out.write(buf, 0, r);
                        written += r;
                        progress.put(idx, written);
                    }
                    out.flush();
                }

                // validate chunk size
                long actual = Files.size(Paths.get("chunk_" + idx + ".tmp"));
                if (expectedLen > 0 && actual != expectedLen) {
                    // incomplete chunk — retry
                    System.err.printf("Chunk %d size mismatch (expected=%d, actual=%d). Attempt %d/%d%n",
                            idx, expectedLen, actual, attempt, maxAttempts);
                    // small backoff
                    Thread.sleep(500L * attempt);
                    continue;
                }

                // success
                return;

            } catch (Exception e) {
                System.err.printf("Chunk %d failed (attempt %d/%d): %s%n", idx, attempt, maxAttempts, e.getMessage());
                // exponential backoff
                Thread.sleep(500L * attempt);
            } finally {
                if (conn != null) conn.disconnect();
            }
        }

        throw new IOException("Chunk " + idx + " failed after retries");
    }
}
