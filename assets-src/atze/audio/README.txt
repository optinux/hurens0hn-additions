Atze Schroeder Audio Source Folder
==================================
Drop up to 3 audio clips here (.mp3, .wav, .ogg, .flac, .m4a, .aac) and run:
  python3 scripts/build_atze_audio.py

The script trims silence, normalizes loudness, converts each clip to mono OGG Vorbis
(required by Minecraft for 3D positional audio attenuation), and updates sounds.json.
Any missing slots (fewer than 3 clips) use synthesized neutral placeholder chimes.
