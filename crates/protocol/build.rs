fn main() -> Result<(), Box<dyn std::error::Error>> {
    // Use a vendored protoc so builds don't depend on a system install.
    let protoc = protoc_bin_vendored::protoc_bin_path()?;
    prost_build::Config::new()
        .protoc_executable(protoc)
        .compile_protos(&["proto/porthole.proto"], &["proto/"])?;
    println!("cargo:rerun-if-changed=proto/porthole.proto");
    Ok(())
}
