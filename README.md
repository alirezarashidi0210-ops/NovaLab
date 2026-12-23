# NovaLab

NovaLab is a phone-side test project for checking whether GGUF models can run locally on this Android device.

## Current plan

- Build the official `llama.cpp` Android sample in GitHub Actions (cloud build; no NDK installation is needed on the phone).
- Restrict the APK to `arm64-v8a` for the target Samsung A05.
- Install the APK and test with a GGUF file selected from device storage.
- Only after the engine is verified, create a small NovaLab-specific Java interface and later consider integrating the engine into Nova.

## Build

Open the **Actions** tab and run **Build NovaLab test APK** (or push a commit). The workflow checks out the official `ggml-org/llama.cpp` project and builds its maintained Android sample, changing the app ID to `com.nova.lab`.

The model is not bundled in the APK. Select a GGUF file on the phone from the app's model picker. Keep in mind that a small file can still require substantially more RAM while running.

## Upstream

The native inference engine and sample app come from [ggml-org/llama.cpp](https://github.com/ggml-org/llama.cpp), licensed under the MIT License. This repository's workflow builds that upstream Android sample rather than copying its source into this repository.

## Status

Initial engine-validation stage. This is not yet the final Nova assistant or a custom Persian chat UI.
