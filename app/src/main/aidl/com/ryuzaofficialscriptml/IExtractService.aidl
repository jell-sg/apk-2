package com.ryuzaofficialscriptml;

import android.os.ParcelFileDescriptor;
import com.ryuzaofficialscriptml.IExtractCallback;

interface IExtractService {
    String scan(in ParcelFileDescriptor zipFd) = 1;
    String extract(in ParcelFileDescriptor countZipFd, in ParcelFileDescriptor extractZipFd, String destination, String selectedCategories, boolean overwriteExisting, IExtractCallback callback) = 2;
    String preview(in ParcelFileDescriptor zipFd, String destination, String selectedCategories) = 3;
    String listDownloadZipFiles(String directoryPath) = 4;
    ParcelFileDescriptor openDownloadZip(String filePath) = 5;
    boolean ping() = 6;
    String backupExisting(in ParcelFileDescriptor zipFd, String destination, String selectedCategories, in ParcelFileDescriptor backupOutputFd, IExtractCallback callback) = 7;
    String backupAllAssets(String destination, in ParcelFileDescriptor backupOutputFd, IExtractCallback callback) = 8;
    String restoreBackup(in ParcelFileDescriptor backupZipFd, String destination, IExtractCallback callback) = 9;
    String probeAssetAccess(String destination) = 10;
    void previewToFile(in ParcelFileDescriptor zipFd, String destination, String selectedCategories, in ParcelFileDescriptor resultFd) = 11;
    void backupExistingToFile(in ParcelFileDescriptor zipFd, String destination, String selectedCategories, in ParcelFileDescriptor backupOutputFd, in ParcelFileDescriptor resultFd, IExtractCallback callback) = 12;
    void restoreBackupToFile(in ParcelFileDescriptor backupZipFd, String destination, in ParcelFileDescriptor resultFd, IExtractCallback callback) = 13;
    void destroy() = 16777114;
}
