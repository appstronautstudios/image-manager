package com.appstronautstudios.imagemanagerdemo;

import android.Manifest;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.text.HtmlCompat;

import com.appstronautstudios.imagemanager.managers.ImageManager;
import com.appstronautstudios.imagemanager.utils.SuccessFailListener;
import com.example.imagemanager.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

public class MainActivity extends AppCompatActivity {

    private static final String IMAGE_FOLDER = "Image Manager Demo";
    private static final String KEY_CURRENT_URI = "key_current_uri";
    private static final String KEY_CURRENT_FILE_PATH = "key_current_file_path";
    private static final String KEY_CURRENT_SAMPLE_RES_ID = "key_current_sample_res_id";

    private static final int[] SAMPLE_DRAWABLES = new int[]{
            R.drawable.forest_1, R.drawable.forest_2, R.drawable.forest_3,
            R.drawable.forest_4, R.drawable.forest_5, R.drawable.forest_6,
            R.drawable.forest_7, R.drawable.forest_8, R.drawable.forest_9,
            R.drawable.forest_10, R.drawable.forest_11, R.drawable.forest_12
    };

    private Uri currentUri;
    private String currentFilePath;
    private final Random random = new Random();
    private int currentSampleResId;

    private LinearLayout savedGalleryLayout;
    private TextView txtGalleryStatus;
    private ImageView cropView;
    private ImageView fitView;

    private final ActivityResultLauncher<String> viewExifLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) showExifForUri(uri, "EXIF Metadata");
            });

    private final ActivityResultLauncher<String> viewStrippedExifLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri == null) return;
                File tempFile = new File(getCacheDir(), "strip_test_" + System.currentTimeMillis() + ".jpg");
                try (InputStream is = getContentResolver().openInputStream(uri);
                     FileOutputStream fos = new FileOutputStream(tempFile)) {
                    if (is == null) throw new IOException("Unable to open stream");
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = is.read(buf)) > 0) {
                        fos.write(buf, 0, len);
                    }
                    fos.flush();

                    HashMap<String, String> before = ImageManager.getAllExifData(tempFile);
                    ImageManager.stripSensitiveExifData(tempFile);
                    HashMap<String, String> after = ImageManager.getAllExifData(tempFile);

                    HashMap<String, String> removed = new HashMap<>();
                    for (String key : before.keySet()) {
                        if (!after.containsKey(key)) {
                            removed.put(key, before.get(key));
                        }
                    }

                    showStrippedExifComparisonDialog(removed, after);
                } catch (Exception e) {
                    showAlert("Strip Failed", e.getLocalizedMessage());
                } finally {
                    if (tempFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        tempFile.delete();
                    }
                }
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(),
            success -> {
                if (!success || currentUri == null) return;
                try {
                    Bitmap bitmap = decodeUriToBitmap(currentUri);
                    if (bitmap == null) throw new IOException("Failed to decode captured image");

                    ImageManager.getInstance().saveToGallery(
                            this,
                            bitmap,
                            IMAGE_FOLDER,
                            "camera_" + System.currentTimeMillis(),
                            createGallerySaveListener("Camera photo saved"));
                } catch (Exception e) {
                    showAlert("Error", "Failed to process captured photo.");
                } finally {
                    cleanupTempCaptureFile();
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (granted) {
                    launchCamera();
                } else {
                    Toast.makeText(this, "Camera permission required", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (savedInstanceState != null) {
            currentUri = savedInstanceState.getParcelable(KEY_CURRENT_URI);
            currentFilePath = savedInstanceState.getString(KEY_CURRENT_FILE_PATH);
            currentSampleResId = savedInstanceState.getInt(KEY_CURRENT_SAMPLE_RES_ID, 0);
        }

        ImageView sampleImageView = findViewById(R.id.sample_image_view);
        View viewCaptureTarget = findViewById(R.id.view_capture_target);
        savedGalleryLayout = findViewById(R.id.saved_gallery_layout);
        txtGalleryStatus = findViewById(R.id.txt_gallery_status);
        cropView = findViewById(R.id.img_scaled_crop);
        fitView = findViewById(R.id.img_scaled_fit);

        if (currentSampleResId != 0) {
            applySampleDrawable(sampleImageView, currentSampleResId);
        } else {
            setRandomSampleImage(sampleImageView);
        }

        View btnChangeImage = findViewById(R.id.btn_change_image);
        if (btnChangeImage != null) {
            btnChangeImage.setOnClickListener(v -> setRandomSampleImage(sampleImageView));
        }

        // Test 1: View EXIF
        findViewById(R.id.btn_exif).setOnClickListener(v -> viewExifLauncher.launch("image/*"));

        // Test 2: View Stripped EXIF
        findViewById(R.id.btn_view_stripped_exif).setOnClickListener(v -> viewStrippedExifLauncher.launch("image/*"));

        // Test 3: Share Image
        findViewById(R.id.btn_share_image).setOnClickListener(v -> {
            Bitmap bmp = ImageManager.getInstance().getBitmapFromImageView(sampleImageView);
            if (bmp != null) {
                ImageManager.getInstance().shareImageWithoutPermissions(this, bmp);
            }
        });

        findViewById(R.id.btn_share_transparent).setOnClickListener(v -> {
            Bitmap bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            p.setColor(Color.RED);
            c.drawCircle(100, 100, 75, p);
            p.setTextSize(16);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("This area is transparent", 100, 20, p);
            ImageManager.getInstance().shareImageWithoutPermissions(this, bmp);
        });

        // Test 4: Save Image, Save View, Take Photo + Unified Saved Gallery
        findViewById(R.id.btn_save_image).setOnClickListener(v -> {
            Bitmap bmp = ImageManager.getInstance().getBitmapFromImageView(sampleImageView);
            if (bmp != null) {
                ImageManager.getInstance().saveToGallery(
                        this,
                        bmp,
                        IMAGE_FOLDER,
                        "image_" + System.currentTimeMillis(),
                        createGallerySaveListener("Sample image saved"));
            }
        });

        findViewById(R.id.btn_save_view).setOnClickListener(v -> {
            Bitmap bmp = ImageManager.getInstance().viewToBitmap(viewCaptureTarget);
            if (bmp != null) {
                ImageManager.getInstance().saveToGallery(
                        this,
                        bmp,
                        IMAGE_FOLDER,
                        "view_" + System.currentTimeMillis(),
                        createGallerySaveListener("View snapshot saved"));
            }
        });

        findViewById(R.id.btn_photo).setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                launchCamera();
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        findViewById(R.id.btn_refresh_gallery).setOnClickListener(v -> refreshSavedGallery());
        refreshSavedGallery();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshSavedGallery();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putParcelable(KEY_CURRENT_URI, currentUri);
        outState.putString(KEY_CURRENT_FILE_PATH, currentFilePath);
        outState.putInt(KEY_CURRENT_SAMPLE_RES_ID, currentSampleResId);
    }

    private void setRandomSampleImage(ImageView imageView) {
        if (SAMPLE_DRAWABLES.length == 0) return;
        int nextResId = SAMPLE_DRAWABLES[random.nextInt(SAMPLE_DRAWABLES.length)];
        if (SAMPLE_DRAWABLES.length > 1) {
            while (nextResId == currentSampleResId) {
                nextResId = SAMPLE_DRAWABLES[random.nextInt(SAMPLE_DRAWABLES.length)];
            }
        }
        currentSampleResId = nextResId;
        applySampleDrawable(imageView, currentSampleResId);
    }

    private void applySampleDrawable(ImageView imageView, int drawableResId) {
        imageView.setImageResource(drawableResId);
        updateScalingPreviews(drawableResId);
    }

    private void updateScalingPreviews(int drawableResId) {
        Bitmap sample = BitmapFactory.decodeResource(getResources(), drawableResId);
        if (sample == null) return;
        if (cropView != null) {
            cropView.setImageBitmap(ImageManager.createScaledBitmap(sample, 300, 300, ImageManager.ScalingLogic.CROP));
        }
        if (fitView != null) {
            fitView.setImageBitmap(ImageManager.createScaledBitmap(sample, 300, 300, ImageManager.ScalingLogic.FIT));
        }
    }

    private SuccessFailListener createGallerySaveListener(String successMessage) {
        return new SuccessFailListener() {
            @Override
            public void success(Object object) {
                refreshSavedGallery();
                Toast.makeText(MainActivity.this, successMessage, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void failure(Object object) {
                Toast.makeText(MainActivity.this, ((Exception) object).getLocalizedMessage(), Toast.LENGTH_SHORT).show();
            }
        };
    }

    private void refreshSavedGallery() {
        savedGalleryLayout.removeAllViews();
        List<Uri> savedUris = querySavedAlbumImages();

        if (savedUris.isEmpty()) {
            txtGalleryStatus.setText("Saved Gallery: 0 images in " + IMAGE_FOLDER);
            return;
        }

        txtGalleryStatus.setText("Saved Gallery (" + savedUris.size() + ") — tap thumbnail to inspect");
        int thumbSizePx = (int) (96 * getResources().getDisplayMetrics().density);
        int marginPx = (int) (6 * getResources().getDisplayMetrics().density);

        for (Uri uri : savedUris) {
            ImageView thumb = new ImageView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(thumbSizePx, thumbSizePx);
            params.setMarginEnd(marginPx);
            thumb.setLayoutParams(params);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setBackgroundColor(0xFF333333);
            thumb.setImageURI(uri);
            thumb.setOnClickListener(v -> showSavedImagePreviewDialog(uri));
            savedGalleryLayout.addView(thumb);
        }
    }

    private void showSavedImagePreviewDialog(Uri uri) {
        ImageView preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        preview.setPadding(24, 24, 24, 0);
        preview.setImageURI(uri);

        new AlertDialog.Builder(this)
                .setTitle("Saved Gallery Item")
                .setView(preview)
                .setPositiveButton("Close", null)
                .setNeutralButton("View EXIF", (d, w) -> showExifForUri(uri, "Saved Item EXIF"))
                .show();
    }

    private List<Uri> querySavedAlbumImages() {
        List<Uri> uris = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            String[] projection = {MediaStore.Images.Media._ID};
            String selection = MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?";
            String[] selectionArgs = {"%Pictures/" + IMAGE_FOLDER + "%"};
            String sortOrder = MediaStore.Images.Media.DATE_ADDED + " DESC";

            try (Cursor cursor = getContentResolver().query(collection, projection, selection, selectionArgs, sortOrder)) {
                if (cursor != null) {
                    int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                    while (cursor.moveToNext()) {
                        long id = cursor.getLong(idCol);
                        uris.add(ContentUris.withAppendedId(collection, id));
                    }
                }
            }
        } else {
            File folder = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), IMAGE_FOLDER);
            File[] files = folder.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.isFile()) uris.add(Uri.fromFile(f));
                }
            }
        }
        return uris;
    }

    private void showExifForUri(Uri uri, String title) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) throw new IOException("Null stream");
            HashMap<String, String> exifData = ImageManager.getAllExifData(is);
            if (exifData.isEmpty()) {
                showAlert(title, "No EXIF metadata attributes present.");
                return;
            }
            showScrollableExifDialog(title + " (" + exifData.size() + ")", buildTagSectionHtml(exifData));
        } catch (Exception e) {
            showAlert("File not readable", "Unable to read EXIF from selected image.");
        }
    }

    private void showStrippedExifComparisonDialog(HashMap<String, String> removed, HashMap<String, String> remaining) {
        StringBuilder html = new StringBuilder();

        html.append("<b>Removed Tags (").append(removed.size()).append(")</b><br/>");
        if (removed.isEmpty()) {
            html.append("<i>None</i><br/>");
        } else {
            html.append(buildTagSectionHtml(removed));
        }

        html.append("<br/><b>Remaining Tags (").append(remaining.size()).append(")</b><br/>");
        if (remaining.isEmpty()) {
            html.append("<i>None</i><br/>");
        } else {
            html.append(buildTagSectionHtml(remaining));
        }

        showScrollableExifDialog("View Stripped EXIF", html.toString());
    }

    private String buildTagSectionHtml(HashMap<String, String> tags) {
        StringBuilder sb = new StringBuilder();
        for (String key : new TreeSet<>(tags.keySet())) {
            String value = tags.get(key);
            if (value != null && value.length() > 100) {
                value = value.substring(0, 100) + "...";
            }
            sb.append("<b>")
                    .append(TextUtils.htmlEncode(key))
                    .append("</b>: ")
                    .append(TextUtils.htmlEncode(value))
                    .append("<br/>");
        }
        return sb.toString();
    }

    private void showScrollableExifDialog(String title, String htmlBody) {
        ScrollView scrollView = new ScrollView(this);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        scrollView.setPadding(pad, pad / 2, pad, pad / 2);

        TextView textView = new TextView(this);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        textView.setLineSpacing(0f, 1.15f);
        textView.setText(HtmlCompat.fromHtml(htmlBody, HtmlCompat.FROM_HTML_MODE_LEGACY));
        scrollView.addView(textView);

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(scrollView)
                .setPositiveButton("Close", null)
                .show();
    }

    private void launchCamera() {
        File file = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), System.currentTimeMillis() + ".jpg");
        currentFilePath = file.getAbsolutePath();
        currentUri = FileProvider.getUriForFile(this, getPackageName() + ".imagemanager.shareprovider", file);
        takePictureLauncher.launch(currentUri);
    }

    private Bitmap decodeUriToBitmap(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
            return ImageDecoder.decodeBitmap(source, (decoder, info, src) -> decoder.setMutableRequired(true));
        } else {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(is);
            }
        }
    }

    private void cleanupTempCaptureFile() {
        if (currentFilePath != null) {
            File temp = new File(currentFilePath);
            if (temp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
            currentFilePath = null;
        }
        currentUri = null;
    }

    private void showAlert(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Close", null)
                .show();
    }
}