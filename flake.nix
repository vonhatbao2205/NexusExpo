{
  description = "NEXUS EXPO — Android dev environment (JDK, Android SDK/NDK, emulator, Rust)";

  inputs.nixpkgs.url = "nixpkgs";

  outputs = { self, nixpkgs }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs {
        inherit system;
        config = { allowUnfree = true; android_sdk.accept_license = true; };
      };
      android = pkgs.androidenv.composeAndroidPackages {
        cmdLineToolsVersion = "19.0";
        buildToolsVersions = [ "35.0.0" "36.0.0" "37.0.0" ];
        platformVersions = [ "36" "37.0" ];
        includeEmulator = true;
        includeSystemImages = true;
        systemImageTypes = [ "google_apis" ];
        abiVersions = [ "x86_64" ];
        includeNDK = true;
        ndkVersions = [ "28.2.13676358" ];
        includeSources = false;
        extraLicenses = [
          "android-sdk-preview-license" "android-googletv-license" "android-sdk-arm-dbt-license"
          "google-gdk-license" "intel-android-extra-license" "intel-android-sysimage-license"
          "mips-android-sysimage-license"
        ];
      };
      sdk = android.androidsdk;
      sdkRoot = "${sdk}/libexec/android-sdk";
    in {
      devShells.${system}.default = pkgs.mkShell {
        packages = [ sdk pkgs.jdk21 pkgs.gradle pkgs.rustup pkgs.cargo-ndk pkgs.python3 ];
        ANDROID_HOME = sdkRoot;
        ANDROID_SDK_ROOT = sdkRoot;
        ANDROID_NDK_HOME = "${sdkRoot}/ndk/28.2.13676358";
        JAVA_HOME = "${pkgs.jdk21}";
        GRADLE_OPTS = "-Dorg.gradle.project.android.aapt2FromMavenOverride=${sdkRoot}/build-tools/36.0.0/aapt2";
        shellHook = ''
          if [ -f settings.gradle.kts ]; then echo "sdk.dir=${sdkRoot}" > local.properties; fi
          export PATH="$HOME/.cargo/bin:${sdkRoot}/emulator:${sdkRoot}/platform-tools:$PATH"
        '';
      };
    };
}
