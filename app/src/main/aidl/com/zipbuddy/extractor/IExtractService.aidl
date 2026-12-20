package com.zipbuddy.extractor;

import android.os.ParcelFileDescriptor;

interface IExtractService {
    String extract(in ParcelFileDescriptor zipFd, String destination);
    void destroy() = 16777114;
}
