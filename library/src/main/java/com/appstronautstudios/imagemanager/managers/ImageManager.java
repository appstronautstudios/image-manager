package com.appstronautstudios.imagemanager.managers;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ImageView;

import androidx.core.content.FileProvider;

import com.appstronautstudios.imagemanager.utils.SuccessFailListener;
import com.karumi.dexter.Dexter;
import com.karumi.dexter.PermissionToken;
import com.karumi.dexter.listener.PermissionDeniedResponse;
import com.karumi.dexter.listener.PermissionGrantedResponse;
import com.karumi.dexter.listener.PermissionRequest;
import com.karumi.dexter.listener.single.PermissionListener;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;

public class ImageManager {

    private static final String[] ALL_EXIF_ATTRIBUTES = new String[]{"ImageWidth", "ImageLength",
            "BitsPerSample", "Compression", "PhotometricInterpretation", "Orientation",
            "SamplesPerPixel", "PlanarConfiguration", "YCbCrSubSampling", "YCbCrPositioning",
            "XResolution", "YResolution", "ResolutionUnit", "StripOffsets", "RowsPerStrip",
            "StripByteCounts", "JPEGInterchangeFormat", "JPEGInterchangeFormatLength",
            "TransferFunction", "WhitePoint", "PrimaryChromaticities", "YCbCrCoefficients",
            "ReferenceBlackWhite", "DateTime", "ImageDescription", "Make", "Model", "Software",
            "Artist", "Copyright", "ExifVersion", "FlashpixVersion", "ColorSpace", "Gamma",
            "PixelXDimension", "PixelYDimension", "ComponentsConfiguration",
            "CompressedBitsPerPixel", "MakerNote", "UserComment", "RelatedSoundFile",
            "DateTimeOriginal", "DateTimeDigitized", "OffsetTime", "OffsetTimeOriginal",
            "OffsetTimeDigitized", "SubSecTime", "SubSecTimeOriginal", "SubSecTimeDigitized",
            "ExposureTime", "FNumber", "ExposureProgram", "SpectralSensitivity", "ISOSpeedRatings",
            "PhotographicSensitivity", "OECF", "SensitivityType", "StandardOutputSensitivity",
            "RecommendedExposureIndex", "ISOSpeed", "ISOSpeedLatitudeyyy", "ISOSpeedLatitudezzz",
            "ShutterSpeedValue", "ApertureValue", "BrightnessValue", "ExposureBiasValue",
            "MaxApertureValue", "SubjectDistance", "MeteringMode", "LightSource", "Flash",
            "SubjectArea", "FocalLength", "FlashEnergy", "SpatialFrequencyResponse",
            "FocalPlaneXResolution", "FocalPlaneYResolution", "FocalPlaneResolutionUnit",
            "SubjectLocation", "ExposureIndex", "SensingMethod", "FileSource", "SceneType",
            "CFAPattern", "CustomRendered", "ExposureMode", "WhiteBalance", "DigitalZoomRatio",
            "FocalLengthIn35mmFilm", "SceneCaptureType", "GainControl", "Contrast", "Saturation",
            "Sharpness", "DeviceSettingDescription", "SubjectDistanceRange", "ImageUniqueID",
            "CameraOwnerName", "BodySerialNumber", "LensSpecification",
            "LensMake", "LensModel", "LensSerialNumber", "GPSVersionID", "GPSLatitudeRef",
            "GPSLatitude", "GPSLongitudeRef", "GPSLongitude", "GPSAltitudeRef", "GPSAltitude",
            "GPSTimeStamp", "GPSSatellites", "GPSStatus", "GPSMeasureMode", "GPSDOP",
            "GPSSpeedRef", "GPSSpeed", "GPSTrackRef", "GPSTrack", "GPSImgDirectionRef",
            "GPSImgDirection", "GPSMapDatum", "GPSDestLatitudeRef", "GPSDestLatitude",
            "GPSDestLongitudeRef", "GPSDestLongitude", "GPSDestBearingRef", "GPSDestBearing",
            "GPSDestDistanceRef", "GPSDestDistance", "GPSProcessingMethod", "GPSAreaInformation",
            "GPSDateStamp", "GPSDifferential", "GPSHPositioningError", "InteroperabilityIndex",
            "ThumbnailImageLength", "ThumbnailImageWidth", "ThumbnailOrientation", "DNGVersion",
            "DefaultCropSize", "ThumbnailImage", "PreviewImageStart", "PreviewImageLength",
            "AspectFrame", "SensorBottomBorder", "SensorLeftBorder", "SensorRightBorder",
            "SensorTopBorder", "ISO", "JpgFromRaw", "Xmp", "NewSubfileType", "SubfileType",
            "ExifIFDPointer", "GPSInfoIFDPointer", "InteroperabilityIFDPointer", "SubIFDPointer",
            "CameraSettingsIFDPointer", "ImageProcessingIFDPointer"};

    /**
     * ScalingLogic defines how scaling should be carried out if source and
     * destination image has different aspect ratio.
     * <p>
     * CROP: Scales the image the minimum amount while making sure that at least
     * one of the two dimensions fit inside the requested destination area.
     * Parts of the source image will be cropped to realize this.
     * <p>
     * FIT: Scales the image the minimum amount while making sure both
     * dimensions fit inside the requested destination area. The resulting
     * destination dimensions might be adjusted to a smaller size than
     * requested.
     */
    public static enum ScalingLogic {
        CROP, FIT
    }


    private static final ImageManager INSTANCE = new ImageManager();

    private ImageManager() {
        if (INSTANCE != null) {
            throw new IllegalStateException("Already instantiated");
        }
    }

    public static ImageManager getInstance() {
        return INSTANCE;
    }

    /**
     * get bitmap from provided image view
     *
     * @param imageView ImageView to fetch bitmap from
     * @return bitmap
     */
    public Bitmap getBitmapFromImageView(ImageView imageView) {
        return ((BitmapDrawable) imageView.getDrawable()).getBitmap();
    }

    /**
     * get bitmap from any view. Think screenshot
     *
     * @return bitmap
     */
    public Bitmap viewToBitmap(View view) {
        // define a bitmap with the same size as the view
        Bitmap returnedBitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        // bind a canvas to it
        Canvas canvas = new Canvas(returnedBitmap);
        // set background
        Drawable bgDrawable = view.getBackground();
        if (bgDrawable != null) {
            // has background drawable, then draw it on the canvas
            bgDrawable.draw(canvas);
        } else {
            // does not have background drawable, then draw white background on the canvas
            canvas.drawColor(Color.TRANSPARENT);
        }
        // draw the view on the canvas
        view.draw(canvas);
        // return the bitmap
        return returnedBitmap;
    }

    /**
     * Writes image to cache and shares with an intent flag permission circumventing requirement to
     * write to external storage.
     *
     * <p>Replaces transparent pixels by resolving the activity theme's background color in the
     * following order before falling back to {@link Color#WHITE}:
     * <ol>
     *   <li>{@link android.R.attr#windowBackground} (if defined as a color rather than a drawable)</li>
     *   <li>{@link android.R.attr#colorBackground}</li>
     *   <li>{@link Color#WHITE}</li>
     * </ol>
     *
     * @param activity activity used for cache directory, theme resolution, and starting the chooser
     * @param bitmap   bitmap to share
     */
    public void shareImageWithoutPermissions(Activity activity, Bitmap bitmap) {
        shareImageWithoutPermissions(activity, bitmap, resolveBackgroundColor(activity));
    }

    /**
     * writes image to cache and shares with an intent flag permission circumventing requirement to
     * write to external storage
     *
     * @param activity         activity
     * @param bitmap           bitmap to share
     * @param backgroundColour colour to use in place of transparency
     */
    public void shareImageWithoutPermissions(Activity activity, Bitmap bitmap, int backgroundColour) {
        // create file and folder in app specific cache
        File cacheFolder = new File(activity.getCacheDir(), "images");
        cacheFolder.mkdirs(); // don't forget to make the directory
        File cacheImage = new File(cacheFolder, "temp_image.jpg");

        // write our bitmap to file
        FileOutputStream fos;
        try {
            fos = new FileOutputStream(cacheImage); // overwrites this image every time
            Bitmap flattened = flattenBitmap(bitmap, backgroundColour);
            flattened.compress(Bitmap.CompressFormat.JPEG, 100, fos);
            if (flattened != bitmap) flattened.recycle();
            fos.close();
        } catch (IOException e) {
            e.printStackTrace();
        }

        // get content URI of cached image and send share intent with temp read URI permission
        // https://developer.android.com/reference/android/support/v4/content/FileProvider.html#Permissions
        Uri contentUri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".imagemanager.shareprovider", cacheImage);
        activity.grantUriPermission(activity.getPackageName(), contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (contentUri != null) {
            Intent shareIntent = new Intent();
            shareIntent.setAction(Intent.ACTION_SEND);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); // temp permission for receiving app to read this file
            shareIntent.setDataAndType(contentUri, activity.getContentResolver().getType(contentUri));
            shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
            activity.startActivity(Intent.createChooser(shareIntent, "Choose an app"));
        }
    }

    /**
     * Saves a bitmap to the device's public Pictures album without a completion listener.
     *
     * @param activity  activity used for context, storage access, and permission checks
     * @param bitmap    bitmap to compress and save as JPEG
     * @param albumName album subfolder name under the Pictures directory
     * @param fileName  base file name without extension
     */
    public void saveToGallery(final Activity activity, final Bitmap bitmap, final String albumName, final String fileName) {
        saveToGallery(activity, bitmap, albumName, fileName, null);
    }

    /**
     * Saves a bitmap to the device's public Pictures album and notifies a listener on completion or failure.
     *
     * @param activity  activity used for context, storage access, and permission checks
     * @param bitmap    bitmap to compress and save as JPEG
     * @param albumName album subfolder name under the Pictures directory
     * @param fileName  base file name without extension
     * @param listener  optional listener receiving the saved {@link Uri} on success or an {@link Exception} on failure
     */
    public void saveToGallery(final Activity activity, final Bitmap bitmap, final String albumName, final String fileName, final SuccessFailListener listener) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // saving to scoped storage on android 29+ does not require write_external
            // https://developer.android.com/training/data-storage/shared/media
            Uri uri = saveToGalleryWithoutPermissionCheck(activity, bitmap, albumName, fileName);
            if (listener != null) {
                if (uri != null) {
                    listener.success(uri);
                } else {
                    listener.failure(new Exception("Save failure"));
                }
            }
        } else {
            Dexter.withContext(activity)
                    .withPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    .withListener(new PermissionListener() {
                        @Override
                        public void onPermissionGranted(PermissionGrantedResponse response) {
                            Uri uri = saveToGalleryWithoutPermissionCheck(activity, bitmap, albumName, fileName);
                            if (listener != null) {
                                if (uri != null) {
                                    listener.success(uri);
                                } else {
                                    listener.failure(new Exception("Save failure"));
                                }
                            }
                        }

                        @Override
                        public void onPermissionDenied(PermissionDeniedResponse response) {
                            if (response.isPermanentlyDenied()) {
                                if (listener != null) {
                                    listener.failure(new SecurityException("Permission denied"));
                                }
                            }
                        }

                        @Override
                        public void onPermissionRationaleShouldBeShown(PermissionRequest permission, PermissionToken token) {
                            token.continuePermissionRequest();
                        }
                    }).check();
        }
    }

    /**
     * Inserts and writes a JPEG bitmap to the Pictures album using MediaStore on Android 10+ or
     * delegates to legacy storage.
     *
     * @param activity  activity used to access the content resolver or legacy storage
     * @param bitmap    bitmap to compress and write
     * @param albumName album subfolder name under Pictures
     * @param fileName  base file name without extension
     * @return {@link Uri} of the saved image, or {@code null} if saving failed
     */
    private Uri saveToGalleryWithoutPermissionCheck(final Activity activity, final Bitmap bitmap, final String albumName, final String fileName) {
        // https://proandroiddev.com/working-with-scoped-storage-8a7e7cafea3
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues contentValues = new ContentValues();
            contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            contentValues.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
            contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/" + albumName);
            Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri uri = activity.getContentResolver().insert(collection, contentValues);
            if (uri != null) {
                try {
                    OutputStream out = activity.getContentResolver().openOutputStream(uri);
                    if (out != null) {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
                        out.close();
                    }
                    return uri;
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            return null;
        } else {
            return saveToGalleryLegacyWithoutPermissionCheck(activity, bitmap, albumName, fileName);
        }
    }

    /**
     * Writes a JPEG bitmap directly to the public Pictures album directory and triggers a media
     * scan on pre-Android 10 devices.
     *
     * @param activity  activity used to broadcast the media scanner intent
     * @param bitmap    bitmap to compress and write as {@code .jpg}
     * @param albumName album subfolder name under {@link Environment#DIRECTORY_PICTURES}
     * @param fileName  base file name without extension
     * @return file {@link Uri} of the saved image, or {@code null} if creation or writing failed
     */
    private Uri saveToGalleryLegacyWithoutPermissionCheck(Activity activity, Bitmap bitmap, String albumName, String fileName) {
        // create image folder if does not exist
        File imagesFolder = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), albumName);
        if (!imagesFolder.mkdirs() && !imagesFolder.isDirectory()) {
            String state = Environment.getExternalStorageState();
            if (Environment.MEDIA_MOUNTED.equals(state)) {
                // failed to create and is not a directory. Something went wrong...
                return null;
            }
        }

        // delete image if already exists so FOS can create a new one
        File image = new File(imagesFolder, fileName + ".jpg");
        if (image.exists()) {
            // image already exists, deleting to start from clean state
            if (!image.delete()) {
                // failed to delete
                return null;
            }
        }

        // compress bitmap and write to file stream. FOS creates file if does not exist
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(image);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.flush();
            out.close();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }

        // get Uri from saved image
        Uri uriSavedImage = Uri.fromFile(image);

        // media scan the new file so it shows up in the gallery
        Intent mediaScanIntent = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
        mediaScanIntent.setData(uriSavedImage);
        activity.sendBroadcast(mediaScanIntent);

        return uriSavedImage;
    }

    public static HashMap<String, String> getAllExifData(File file) throws IOException {
        ExifInterface exifInterface = new ExifInterface(file.getAbsolutePath());
        return getAllExifData(exifInterface);
    }

    public static HashMap<String, String> getAllExifData(InputStream inputStream) throws IOException {
        ExifInterface exifInterface = new ExifInterface(inputStream);
        return getAllExifData(exifInterface);
    }

    public static HashMap<String, String> getAllExifData(ExifInterface exifInterface) throws IOException {
        HashMap<String, String> data = new HashMap<>();
        for (String key : ALL_EXIF_ATTRIBUTES) {
            String valueForKey = exifInterface.getAttribute(key);
            if (valueForKey != null && !valueForKey.isEmpty()) data.put(key, valueForKey);
        }
        return data;
    }

    /**
     * Clears author, GPS location, and camera make/model/maker-note EXIF attributes on the given
     * image file in place.
     *
     * @param file image file whose sensitive EXIF metadata should be stripped and saved
     * @throws RuntimeException wrapping an {@link IOException} if reading or saving EXIF attributes fails
     */
    public static void stripSensitiveExifData(File file) {
        try {
            ExifInterface exifInterface = new ExifInterface(file.getAbsolutePath());
            // author
            exifInterface.setAttribute(ExifInterface.TAG_ARTIST, null);
            // location information
            exifInterface.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_AREA_INFORMATION, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DEST_BEARING, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DEST_BEARING_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DEST_DISTANCE, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DEST_DISTANCE_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DEST_LATITUDE, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DEST_LATITUDE_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DEST_LONGITUDE, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DEST_LONGITUDE_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DIFFERENTIAL, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_DOP, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_LATITUDE, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_MAP_DATUM, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_MEASURE_MODE, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_SATELLITES, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_SPEED, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_SPEED_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_STATUS, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_TRACK, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_TRACK_REF, null);
            exifInterface.setAttribute(ExifInterface.TAG_GPS_VERSION_ID, null);
            // device
            exifInterface.setAttribute(ExifInterface.TAG_MAKE, null);
            exifInterface.setAttribute(ExifInterface.TAG_MAKER_NOTE, null);
            exifInterface.setAttribute(ExifInterface.TAG_MODEL, null);
            exifInterface.saveAttributes();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Utility function for creating a scaled version of an existing bitmap
     *
     * @param unscaledBitmap Bitmap to scale
     * @param dstWidth       Wanted width of destination bitmap
     * @param dstHeight      Wanted height of destination bitmap
     * @param scalingLogic   Logic to use to avoid image stretching
     * @return New scaled bitmap object
     */
    public static Bitmap createScaledBitmap(Bitmap unscaledBitmap, int dstWidth, int dstHeight,
                                            ScalingLogic scalingLogic) {
        Rect srcRect = calculateSrcRect(unscaledBitmap.getWidth(), unscaledBitmap.getHeight(),
                dstWidth, dstHeight, scalingLogic);
        Rect dstRect = calculateDstRect(unscaledBitmap.getWidth(), unscaledBitmap.getHeight(),
                dstWidth, dstHeight, scalingLogic);
        Bitmap scaledBitmap = Bitmap.createBitmap(dstRect.width(), dstRect.height(),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(scaledBitmap);
        canvas.drawBitmap(unscaledBitmap, srcRect, dstRect, new Paint(Paint.FILTER_BITMAP_FLAG));

        return scaledBitmap;
    }

    /**
     * Calculate optimal down-sampling factor given the dimensions of a source
     * image, the dimensions of a destination area and a scaling logic.
     *
     * @param srcWidth     Width of source image
     * @param srcHeight    Height of source image
     * @param dstWidth     Width of destination area
     * @param dstHeight    Height of destination area
     * @param scalingLogic Logic to use to avoid image stretching
     * @return Optimal down scaling sample size for decoding
     */
    public static int calculateSampleSize(int srcWidth, int srcHeight, int dstWidth, int dstHeight,
                                          ScalingLogic scalingLogic) {
        if (scalingLogic == ScalingLogic.FIT) {
            final float srcAspect = (float) srcWidth / (float) srcHeight;
            final float dstAspect = (float) dstWidth / (float) dstHeight;

            if (srcAspect > dstAspect) {
                return srcWidth / dstWidth;
            } else {
                return srcHeight / dstHeight;
            }
        } else {
            final float srcAspect = (float) srcWidth / (float) srcHeight;
            final float dstAspect = (float) dstWidth / (float) dstHeight;

            if (srcAspect > dstAspect) {
                return srcHeight / dstHeight;
            } else {
                return srcWidth / dstWidth;
            }
        }
    }

    /**
     * Calculates source rectangle for scaling bitmap
     *
     * @param srcWidth     Width of source image
     * @param srcHeight    Height of source image
     * @param dstWidth     Width of destination area
     * @param dstHeight    Height of destination area
     * @param scalingLogic Logic to use to avoid image stretching
     * @return Optimal source rectangle
     */
    public static Rect calculateSrcRect(int srcWidth, int srcHeight, int dstWidth, int dstHeight,
                                        ScalingLogic scalingLogic) {
        if (scalingLogic == ScalingLogic.CROP) {
            final float srcAspect = (float) srcWidth / (float) srcHeight;
            final float dstAspect = (float) dstWidth / (float) dstHeight;

            if (srcAspect > dstAspect) {
                final int srcRectWidth = (int) (srcHeight * dstAspect);
                final int srcRectLeft = (srcWidth - srcRectWidth) / 2;
                return new Rect(srcRectLeft, 0, srcRectLeft + srcRectWidth, srcHeight);
            } else {
                final int srcRectHeight = (int) (srcWidth / dstAspect);
                final int scrRectTop = (int) (srcHeight - srcRectHeight) / 2;
                return new Rect(0, scrRectTop, srcWidth, scrRectTop + srcRectHeight);
            }
        } else {
            return new Rect(0, 0, srcWidth, srcHeight);
        }
    }

    /**
     * Calculates destination rectangle for scaling bitmap
     *
     * @param srcWidth     Width of source image
     * @param srcHeight    Height of source image
     * @param dstWidth     Width of destination area
     * @param dstHeight    Height of destination area
     * @param scalingLogic Logic to use to avoid image stretching
     * @return Optimal destination rectangle
     */
    public static Rect calculateDstRect(int srcWidth, int srcHeight, int dstWidth, int dstHeight,
                                        ScalingLogic scalingLogic) {
        if (scalingLogic == ScalingLogic.FIT) {
            final float srcAspect = (float) srcWidth / (float) srcHeight;
            final float dstAspect = (float) dstWidth / (float) dstHeight;

            if (srcAspect > dstAspect) {
                return new Rect(0, 0, dstWidth, (int) (dstWidth / srcAspect));
            } else {
                return new Rect(0, 0, (int) (dstHeight * srcAspect), dstHeight);
            }
        } else {
            return new Rect(0, 0, dstWidth, dstHeight);
        }
    }

    /**
     * Resolves a solid background color from the given context's theme to use when flattening
     * transparent bitmaps.
     *
     * <p>Theme attributes are checked in the following order:
     * <ol>
     *   <li>{@link android.R.attr#windowBackground} (skipped if it points to a non-color drawable)</li>
     *   <li>{@link android.R.attr#colorBackground}</li>
     * </ol>
     *
     * @param context context whose theme will be queried
     * @return resolved background color ARGB integer, or {@link Color#WHITE} if neither attribute
     * resolves to a color
     */
    public static int resolveBackgroundColor(Context context) {
        android.util.TypedValue tv = new android.util.TypedValue();
        int[] attrs = new int[]{android.R.attr.windowBackground, android.R.attr.colorBackground};
        for (int attr : attrs) {
            if (context.getTheme().resolveAttribute(attr, tv, true)) {
                if (tv.resourceId != 0) {
                    try {
                        return androidx.core.content.ContextCompat.getColor(context, tv.resourceId);
                    } catch (android.content.res.Resources.NotFoundException ignored) {
                        // Drawable windowBackground (e.g., shape/layer-list), fall back to next attribute
                    }
                } else if (tv.type >= android.util.TypedValue.TYPE_FIRST_COLOR_INT
                        && tv.type <= android.util.TypedValue.TYPE_LAST_COLOR_INT) {
                    return tv.data;
                }
            }
        }
        return Color.WHITE;
    }

    /**
     * Composites a bitmap containing transparency onto a solid background color.
     * Returns the original bitmap unchanged if {@link Bitmap#hasAlpha()} is {@code false}.
     *
     * @param src     source bitmap to flatten
     * @param bgColor solid background color ARGB integer drawn behind {@code src}
     * @return a new opaque {@link Bitmap} if {@code src} had alpha, or {@code src} itself if already opaque
     */
    public static Bitmap flattenBitmap(Bitmap src, int bgColor) {
        if (!src.hasAlpha()) return src;
        Bitmap result = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.drawColor(bgColor);
        canvas.drawBitmap(src, 0, 0, null);
        return result;
    }
}