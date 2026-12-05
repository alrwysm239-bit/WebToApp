package com.webforge.shell;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Locale;

/**
 * Pure Java 8 Android SDK ContentProvider for sharing and opening PDFs and downloads
 * with external apps (WPS Office, Chrome, Drive PDF Viewer) without AndroidX dependencies.
 */
public class ShellFileProvider extends ContentProvider {

    public static Uri uriForCacheFile(android.content.Context context, String relativeUnderCache) {
        String authority = context.getPackageName() + ".shellfileprovider";
        String clean = relativeUnderCache == null ? "" : relativeUnderCache.replaceAll("^/+", "");
        return new Uri.Builder()
                .scheme("content")
                .authority(authority)
                .appendPath("cache")
                .appendEncodedPath(clean)
                .build();
    }

    public static Uri uriForFilesDir(android.content.Context context, String relativeUnderFiles) {
        String authority = context.getPackageName() + ".shellfileprovider";
        String clean = relativeUnderFiles == null ? "" : relativeUnderFiles.replaceAll("^/+", "");
        return new Uri.Builder()
                .scheme("content")
                .authority(authority)
                .appendPath("files")
                .appendEncodedPath(clean)
                .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File file = resolveFile(uri);
        if (projection == null) {
            projection = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        }
        String[] cols = new String[projection.length];
        Object[] values = new Object[projection.length];
        int i = 0;
        for (String col : projection) {
            if (OpenableColumns.DISPLAY_NAME.equals(col)) {
                cols[i] = OpenableColumns.DISPLAY_NAME;
                values[i] = file != null ? file.getName() : "document.pdf";
                i++;
            } else if (OpenableColumns.SIZE.equals(col)) {
                cols[i] = OpenableColumns.SIZE;
                values[i] = (file != null && file.exists()) ? file.length() : 0L;
                i++;
            }
        }
        String[] finalCols = new String[i];
        Object[] finalVals = new Object[i];
        System.arraycopy(cols, 0, finalCols, 0, i);
        System.arraycopy(values, 0, finalVals, 0, i);
        MatrixCursor cursor = new MatrixCursor(finalCols, 1);
        cursor.addRow(finalVals);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        File file = resolveFile(uri);
        String name = file != null ? file.getName().toLowerCase(Locale.US) : "";
        if (name.endsWith(".pdf")) {
            return "application/pdf";
        }
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            String ext = name.substring(dot + 1);
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            if (mime != null) return mime;
        }
        return "application/octet-stream";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = resolveFile(uri);
        if (file == null || !file.exists() || !file.isFile()) {
            throw new FileNotFoundException("File not found for URI: " + uri);
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    private File resolveFile(Uri uri) {
        android.content.Context ctx = getContext();
        if (ctx == null || uri == null) return null;
        java.util.List<String> segments = uri.getPathSegments();
        if (segments == null || segments.size() < 2) return null;

        String rootTag = segments.get(0);
        File rootDir;
        if ("cache".equals(rootTag)) {
            rootDir = ctx.getCacheDir();
        } else if ("files".equals(rootTag)) {
            rootDir = ctx.getFilesDir();
        } else if ("ext".equals(rootTag)) {
            rootDir = ctx.getExternalFilesDir(null);
        } else {
            return null;
        }
        if (rootDir == null) return null;

        StringBuilder rel = new StringBuilder();
        for (int idx = 1; idx < segments.size(); idx++) {
            String seg = segments.get(idx);
            if (seg == null || seg.isEmpty() || ".".equals(seg) || "..".equals(seg)) {
                throw new SecurityException("Invalid path segment in URI");
            }
            if (rel.length() > 0) rel.append('/');
            rel.append(seg);
        }

        try {
            File canonicalRoot = rootDir.getCanonicalFile();
            File candidate = new File(canonicalRoot, rel.toString()).getCanonicalFile();
            String rootPath = canonicalRoot.getPath();
            String candPath = candidate.getPath();
            if (!candPath.equals(rootPath) && !candPath.startsWith(rootPath + File.separator)) {
                throw new SecurityException("Path traversal blocked");
            }
            return candidate;
        } catch (IOException e) {
            return null;
        }
    }
}
