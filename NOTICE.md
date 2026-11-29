# NOTICE / attribution

This repository is a **full fork** of the Android application
**APK Editor Plus** (`ru.apkeditor.plus`, version **1.10.0.184**, versionCode **184**),
maintained with its own fixes and improvements.

## Rights

- The original application and all of its code, resources and assets are the property of
  their respective authors — **SteelWorks** / the APK Editor Pro project. No license is
  granted by this repository, and none of the files here are relicensed.
- Upstream open copy: [TimScriptov/ApkEditor](https://github.com/TimScriptov/ApkEditor)
  (v121). This fork builds on that codebase and credits its authors and contributors.
- Third-party components keep their own licenses: smali/baksmali (BSD), dx (Apache-2.0),
  nanohttpd (BSD), gesture-imageview (Apache-2.0), libzip (BSD), and others bundled under
  `libs/` and `src/main/jni/`.

## Signing keys in the tree

`apkEditorPlus/src/main/assets/testkey.pk8`, `testkey.x509.pem`, `editorkey.pk8` and
`editorkey.x509.pem` are the **public AOSP test keys** that the app itself ships to sign
patched APKs. They are not private developer keys, but you should not use them for anything
you distribute.

## Intended use

Research, interoperability and modding of the application by its owner. Do not redistribute
the resulting APK if you have no rights to the original application. No warranty of any kind.

## AndroidX AppCompat translation excerpts

`AndroidUiTranslations.java` contains Russian translations adapted from AndroidX AppCompat (The Android Open Source Project), Apache License 2.0. Upstream: https://github.com/androidx/androidx/tree/androidx-main/appcompat/appcompat/src/main/res . A copy of the license is bundled at `apkEditorPlus/src/main/assets/licenses/androidx-apache-2.0.txt`.

## Ace editor syntax modes

The web editor bundles additional syntax modules from `ace-builds` 1.4.1 (Ace by
Ajax.org and contributors), under the BSD 3-Clause license. The license text is
in `httpServer/src/main/assets/web/ACE-LICENSE.txt`. The additional modes are
stored in `httpServer/src/main/assets/web/ace-extra-modes.zip`; the smali mode
is implemented separately in `mode-smali.js`.
