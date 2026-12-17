# Field guide to planetary life

Right-click a resident with an empty hand to hear them speak and read their dialogue. Ask again for another line. Orri brokers open the exchange. The freight counters, Tatooine guides and Ilum mentors retain their own interactions.

## New arrivals

| Resident | Look for | Where to meet one |
| --- | --- | --- |
| Ithorian Botanist | An arched neck, two side mouths and a seedling in a brass flask | Theed, Coruscant, Tatooine or a visiting field expedition |
| Seln Surveyor | Four eyes, mobile ears and an instrument pack | Tatooine markets, Kamino, Coruscant or a field expedition |
| Veyr Navigator | Facial tendrils, blue eyes and a light mantle | Naboo's quays, Kamino's atriums or Coruscant |

Creative mode has a spawn egg for each species. Each citizen species has six palettes, each animal has three. Their appearance and voice register follow the individual across saves.

## Watching wildlife

- Offer wheat to a Dune Bellow or Rime Strider, berries to a Canopy Vix, iron nuggets to an Iron Tusk or Crater Mite, raw copper to a Rust Sail, and magma cream to a Cinder Newt.
- Watch for Rime Striders south of Ilum's threshold, and look for Canopy Vix beyond Theed. Herds can regroup and answer one another across short distances.
- The ten Ad Astra and Star Wars expansion surfaces use their native wildlife when the corresponding pack is present. Researchers visit temperate, breathable worlds and sometimes visit Overworld villages by day.
- Natural arrivals require mob spawning and simulated chunks near a player. Give the population time to arrive. Existing terrain needs no regeneration.

## Voice assets

The 45 clips in this update come from the supplied recording `KOTOR Alien Dialogue - Ithorians.mp3`. The English dialogue is original flavor text. The audio is alien speech and does not translate the lines literally.

To rebuild the clips and mouth timing, use Python with NumPy and SoundFile and run `python tools/gen_alien_voices.py "path/to/KOTOR Alien Dialogue - Ithorians.mp3"`. The script writes mono Ogg Vorbis files, sound registrations and the animation timing table. The source MP3 is kept outside the repository.
