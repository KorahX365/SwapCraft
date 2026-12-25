use jni::JNIEnv;
use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jbyteArray, jint, jstring};
use libdeflater::{CompressionLvl, Compressor, Decompressor};
use sha2::{Digest, Sha256};

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_swapcraft_nativebridge_RustNative_deflateRaw(
    env: JNIEnv,
    _class: JClass,
    input: JByteArray,
) -> jbyteArray {
    let Ok(bytes) = env.convert_byte_array(input) else {
        return std::ptr::null_mut();
    };
    let mut compressor = Compressor::new(CompressionLvl::default());
    let max_len = compressor.deflate_compress_bound(bytes.len());
    let mut out = vec![0u8; max_len];
    let Ok(written) = compressor.deflate_compress(&bytes, &mut out) else {
        return std::ptr::null_mut();
    };
    env.byte_array_from_slice(&out[..written])
        .map(|arr| arr.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_swapcraft_nativebridge_RustNative_inflateRaw(
    env: JNIEnv,
    _class: JClass,
    input: JByteArray,
    expected_len: jint,
) -> jbyteArray {
    let Ok(bytes) = env.convert_byte_array(input) else {
        return std::ptr::null_mut();
    };
    if expected_len <= 0 || expected_len > 64 * 1024 * 1024 {
        return std::ptr::null_mut();
    }
    let mut decompressor = Decompressor::new();
    let mut out = vec![0u8; expected_len as usize];
    let Ok(written) = decompressor.deflate_decompress(&bytes, &mut out) else {
        return std::ptr::null_mut();
    };
    env.byte_array_from_slice(&out[..written])
        .map(|arr| arr.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_swapcraft_nativebridge_RustNative_sha256Hex(
    env: JNIEnv,
    _class: JClass,
    input: JByteArray,
) -> jstring {
    let Ok(bytes) = env.convert_byte_array(input) else {
        return std::ptr::null_mut();
    };
    let digest = Sha256::digest(&bytes);
    let mut hex = String::with_capacity(64);
    for b in digest {
        use std::fmt::Write;
        let _ = write!(hex, "{b:02x}");
    }
    env.new_string(hex)
        .map(JString::into_raw)
        .unwrap_or(std::ptr::null_mut())
}
