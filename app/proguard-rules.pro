# Keep Compose and Hilt entry points
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Tink (security-crypto) references compile-time ErrorProne annotations
-dontwarn com.google.errorprone.annotations.**
