# Project-specific shrinking rules belong here.

# Reflection used by setExifAttributeUnicode() in MediaImage.kt to write UTF-8/UTF-16BE
# EXIF tags (UserComment / ImageDescription) with androidx.exifinterface.
-keepclassmembers class androidx.exifinterface.media.ExifInterface {
    java.util.HashMap[] mAttributes;
}
-keep class androidx.exifinterface.media.ExifInterface$ExifAttribute {
    <init>(int, int, byte[]);
}
