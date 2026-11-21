# Roadmap

## Phase 1 — Core playback
- [x] Local audio scan
- [x] Media3 playback
- [x] Background MediaSession
- [x] Search
- [x] Source-scoped queue (library/search/playlist)
- [x] Shuffle and repeat
- [x] Album art from MediaStore
- [x] Persistent playlists and add-to-playlist

## Phase 2 — File operations
- [ ] Delete original media using MediaStore.createDeleteRequest
- [ ] Rename original file with system-approved MediaStore write flow
- [ ] Edit embedded metadata for MP3, FLAC, M4A and OGG
- [ ] Replace embedded artwork in the source media file
- [ ] Refresh MediaStore after every successful file mutation

## Phase 3 — Player quality
- [ ] Queue screen and drag reorder
- [ ] Mini-player
- [ ] Persist queue and playback position
- [ ] Favorites and history
- [ ] Sleep timer
- [ ] Bluetooth/headset behavior tests
- [ ] Audio focus and interruptions tests

## Phase 4 — Release
- [ ] Build and install debug APK
- [ ] Test on Android 16 / HyperOS
- [ ] Fix runtime and permission issues
- [ ] Release APK and signed bundle
