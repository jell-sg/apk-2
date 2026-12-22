package com.zipbuddy.extractor;

import android.os.ParcelFileDescriptor;
import com.zipbuddy.extractor.IExtractCallback;

interface IExtractService {
    String scan(in ParcelFileDescriptor zipFd) = 1;
    String extract(in ParcelFileDescriptor countZipFd, in ParcelFileDescriptor extractZipFd, String destination, String selectedCategories, boolean overwriteExisting, IExtractCallback callback) = 2;
    String preview(in ParcelFileDescriptor zipFd, String destination, String selectedCategories) = 3;
    String listDownloadZipFiles(String directoryPath) = 4;
    ParcelFileDescriptor openDownloadZip(String filePath) = 5;
    void destroy() = 16777114;
}
