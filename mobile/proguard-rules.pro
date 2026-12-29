-keepattributes *Annotation*

# The QR scanner creates these by reflection; its own rule doesn't keep the constructors, which crashes release builds
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
