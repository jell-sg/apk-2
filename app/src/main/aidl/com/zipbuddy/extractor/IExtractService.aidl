package com.zipbuddy.extractor;

import android.os.ParcelFileDescriptor;
import com.zipbuddy.extractor.IExtractCallback;

interface IExtractService {
    String scan(in ParcelFileDescriptor zipFd) = 1;
    String extract(in ParcelFileDescriptor countZipFd, in ParcelFileDescriptor extractZipFd, String destination, String selectedCategories, IExtractCallback callback) = 2;
    void destroy() = 16777114;
}
