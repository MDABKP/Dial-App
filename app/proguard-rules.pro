# Services, activities and receivers declared in the manifest are kept automatically by AGP.
# Add project-specific rules below if release builds start failing at runtime.

# libphonenumber loads its metadata by resource path
-keep class com.google.i18n.phonenumbers.** { *; }
-dontwarn com.google.i18n.phonenumbers.**
