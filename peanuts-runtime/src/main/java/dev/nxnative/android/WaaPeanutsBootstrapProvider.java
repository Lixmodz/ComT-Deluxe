package dev.nxnative.android;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;

/** Initializes the upstream runtime in every Android process without replacing WAA's Hilt Application. */
public final class WaaPeanutsBootstrapProvider extends ContentProvider {
    @Override public boolean onCreate() {
        if (getContext() != null) {
            PathUtil.app = getContext().getApplicationContext();
            dev.peanuts.build.Kits.attach(getContext());
        }
        return true;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
