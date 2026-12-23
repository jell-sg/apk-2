package com.ryuzaofficialscriptml;

interface IExtractCallback {
    void onProgress(int currentFile, int totalFiles, long bytesWritten, long totalBytes);
}
