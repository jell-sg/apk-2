package com.zipbuddy.extractor;

interface IExtractCallback {
    void onProgress(int currentFile, int totalFiles, long bytesWritten, long totalBytes);
}
