# Keep all ONNX Runtime classes, enums, fields, and methods because libonnxruntime4j_jni.so
# looks them up dynamically by name via JNI FindClass / GetMethodID (e.g., TensorInfo,
# OnnxTensor, OnnxJavaType, OrtException).
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
