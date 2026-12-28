package com.ryuzaofficialscriptml;

interface IExtractCallback {
    void onProgress(int currentFile, int totalFiles, long bytesWritten, long totalBytes);
    void onFileEvent(String phase, String relativePath);
}
