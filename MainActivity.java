package com.sparknova.musicplayer;
import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.MenuItem;
import android.widget.*;
import android.widget.PopupMenu;
import android.database.Cursor;
import android.provider.MediaStore;
import android.media.MediaPlayer;
import android.media.AudioManager;
import android.Manifest;
import android.content.pm.PackageManager;
import android.app.AlertDialog;
import android.content.DialogInterface;
import java.util.ArrayList;
import java.util.HashSet;
import java.io.File;
import java.util.HashMap;
import java.util.Collections;
import android.os.Handler;
import android.media.MediaMetadataRetriever;
import android.graphics.BitmapFactory;
import android.widget.RelativeLayout;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

public class MainActivity extends Activity {
	ListView listSongs, listPlaylists, listFolders, listArtists, listFavorites;
	ArrayList<String> songList, songPaths, playlistNames, folderList, artistList, favoriteList;
	ArrayList<String> currentSongList, currentSongPaths;
	ArrayList<String> filteredSongList, filteredSongPaths;
	ArrayAdapter<String> adapter, playlistAdapter, folderAdapter, artistAdapter, favoriteAdapter;
	MediaPlayer mediaPlayer;
	AudioManager audioManager;
	AudioManager.OnAudioFocusChangeListener audioFocusListener = new AudioManager.OnAudioFocusChangeListener() {
		@Override
		public void onAudioFocusChange(int focusChange) {
			if (focusChange == AudioManager.AUDIOFOCUS_LOSS
				|| focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
				// Another app started playing audio - stop our playback
				if (mediaPlayer != null && mediaPlayer.isPlaying()) {
					mediaPlayer.pause();
					btnPlayPause.setText("\u25B6");
					miniPlayPauseBtn.setText("\u25B6");
					stopSeekUpdater();
					showMusicNotification(notifTitle, notifArtist);
				}
			}
		}
	};
	Button btnSongs, btnPlaylist, btnFolder, btnFavorites, btnAlbums, btnArtists;
	TextView txtEmptyPlaylist, txtTitle;
	SearchView searchView;
	HashSet<String> favoritePaths;
	HashMap<String, ArrayList<String>> playlistsMap;

	// Now Playing fields
	int currentIndex = -1;
	boolean isLooping = false;
	boolean isShuffling = false;
	Handler seekHandler = new Handler();
	Runnable seekUpdater;
	RelativeLayout nowPlayingLayout;
	SeekBar seekBar;
	TextView txtSongTitle, txtArtistAlbum, txtCurrentTime, txtTotalTime;
	Button btnPlayPause, btnLoop, btnShuffle;
	ImageView imgAlbumArt;

	// Mini Player fields
	RelativeLayout miniPlayer;
	TextView miniSongTitle, miniArtistName;
	ImageView miniAlbumArt;
	Button miniPlayPauseBtn;

	// Notification fields
	static final String ACTION_PLAY_PAUSE = "com.sparknova.musicplayer.PLAY_PAUSE";
	static final String ACTION_NEXT       = "com.sparknova.musicplayer.NEXT";
	static final String ACTION_PREV       = "com.sparknova.musicplayer.PREV";
	static final String CHANNEL_ID        = "sparknova_channel";
	static final int    NOTIF_ID          = 1;
	NotificationManager notifManager;
	BroadcastReceiver notifReceiver;
	String notifTitle  = "";
	String notifArtist = "";

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		getActionBar().hide();
		setContentView(R.layout.activity_main);
		setContentView(R.layout.activity_main);

		audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

		// Find all views
		btnSongs = findViewById(R.id.btnSongs);
		btnPlaylist = findViewById(R.id.btnPlaylist);
		btnFolder = findViewById(R.id.btnFolder);
		btnFavorites = findViewById(R.id.btnFavorites);
		btnAlbums = findViewById(R.id.btnAlbums);
		btnArtists = findViewById(R.id.btnArtists);
		listSongs = findViewById(R.id.listSongs);
		listPlaylists = findViewById(R.id.listPlaylists);
		listFolders = findViewById(R.id.listFolders);
		listArtists = findViewById(R.id.listArtists);
		listFavorites = findViewById(R.id.listFavorites);
		txtEmptyPlaylist = findViewById(R.id.txtEmptyPlaylist);
		txtTitle = findViewById(R.id.txtTitle);
		searchView = findViewById(R.id.searchView);

		// Now Playing views
		nowPlayingLayout = findViewById(R.id.nowPlayingLayout);
		seekBar = findViewById(R.id.seekBar);
		txtSongTitle = findViewById(R.id.txtSongTitle);
		txtArtistAlbum = findViewById(R.id.txtArtistAlbum);
		txtCurrentTime = findViewById(R.id.txtCurrentTime);
		txtTotalTime = findViewById(R.id.txtTotalTime);
		btnPlayPause = findViewById(R.id.btnPlayPause);
		btnLoop = findViewById(R.id.btnLoop);
		btnShuffle = findViewById(R.id.btnShuffle);
		imgAlbumArt = findViewById(R.id.imgAlbumArt);

		// Mini Player views
		miniPlayer = findViewById(R.id.miniPlayer);
		miniSongTitle = findViewById(R.id.miniSongTitle);
		miniArtistName = findViewById(R.id.miniArtistName);
		miniAlbumArt = findViewById(R.id.miniAlbumArt);
		miniPlayPauseBtn = findViewById(R.id.miniPlayPauseBtn);

		seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
				@Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
					if (fromUser && mediaPlayer != null) mediaPlayer.seekTo(progress);
				}
				@Override public void onStartTrackingTouch(SeekBar sb) {}
				@Override public void onStopTrackingTouch(SeekBar sb) {}
			});

		// Setup lists
		songList = new ArrayList<String>();
		songPaths = new ArrayList<String>();
		currentSongList = new ArrayList<String>();
		currentSongPaths = new ArrayList<String>();
		filteredSongList = new ArrayList<String>();
		filteredSongPaths = new ArrayList<String>();
		playlistNames = new ArrayList<String>();
		folderList = new ArrayList<String>();
		artistList = new ArrayList<String>();
		favoriteList = new ArrayList<String>();
		favoritePaths = new HashSet<String>();
		playlistsMap = new HashMap<String, ArrayList<String>>();

		adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, filteredSongList);
		listSongs.setAdapter(adapter);

		playlistAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, playlistNames);
		listPlaylists.setAdapter(playlistAdapter);

		folderAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, folderList);
		listFolders.setAdapter(folderAdapter);

		artistAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, artistList);
		listArtists.setAdapter(artistAdapter);

		favoriteAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, favoriteList);
		listFavorites.setAdapter(favoriteAdapter);

		loadPlaylists();
		loadFavorites();
		loadPlaylistsMap();

		// Search setup
		searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
				@Override
				public boolean onQueryTextSubmit(String query) { return false; }
				@Override
				public boolean onQueryTextChange(String newText) {
					filterSongs(newText);
					return true;
				}
			});

		// Storage permission - scans audio, photos, and video together on Android 13+
		if (android.os.Build.VERSION.SDK_INT >= 33) {
			ArrayList<String> neededPerms = new ArrayList<String>();
			String[] mediaPerms = {
				"android.permission.READ_MEDIA_AUDIO",
				"android.permission.READ_MEDIA_IMAGES",
				"android.permission.READ_MEDIA_VIDEO"
			};
			for (String p : mediaPerms) {
				if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
					neededPerms.add(p);
				}
			}
			if (!neededPerms.isEmpty()) {
				requestPermissions(neededPerms.toArray(new String[0]), 1);
			}
		} else {
			String permission = Manifest.permission.READ_EXTERNAL_STORAGE;
			if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
				requestPermissions(new String[]{permission}, 1);
			}
		}

		// Notification permission - required at runtime on Android 13+
		if (android.os.Build.VERSION.SDK_INT >= 33) {
			if (checkSelfPermission("android.permission.POST_NOTIFICATIONS")
				!= PackageManager.PERMISSION_GRANTED) {
				requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
			}
		}

		// Song click
		AdapterView.OnItemClickListener songClick = new AdapterView.OnItemClickListener() {
			@Override
			public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
				playSong(position);
			}
		};
		listSongs.setOnItemClickListener(songClick);

		// Song long click
		listSongs.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
				@Override
				public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
					showSongOptions(position);
					return true;
				}
			});

		// Favorites click
		listFavorites.setOnItemClickListener(new AdapterView.OnItemClickListener() {
				@Override
				public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
					currentSongList.clear();
					currentSongPaths.clear();
					for (String path : favoritePaths) {
						int idx = songPaths.indexOf(path);
						if (idx != -1) {
							currentSongList.add(songList.get(idx));
							currentSongPaths.add(path);
						}
					}
					filterSongs("");
					playSong(position);
				}
			});

		// Favorites long click
		listFavorites.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
				@Override
				public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
					final String path = currentSongPaths.get(position);
					final String title = currentSongList.get(position);
					new AlertDialog.Builder(MainActivity.this)
						.setTitle(title)
						.setMessage("Remove from Favorites?")
						.setPositiveButton("Remove", new DialogInterface.OnClickListener() {
							public void onClick(DialogInterface dialog, int which) {
								toggleFavorite(path);
								loadFavoritesList();
							}
						})
						.setNegativeButton("Cancel", null)
						.show();
					return true;
				}
			});

		// Folder click
		listFolders.setOnItemClickListener(new AdapterView.OnItemClickListener() {
				@Override
				public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
					loadSongsFromFolder(folderList.get(position));
				}
			});

		// Artist click
		listArtists.setOnItemClickListener(new AdapterView.OnItemClickListener() {
				@Override
				public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
					loadSongsByArtist(artistList.get(position));
				}
			});

		// Playlist click
		listPlaylists.setOnItemClickListener(new AdapterView.OnItemClickListener() {
				@Override
				public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
					loadSongsFromPlaylist(playlistNames.get(position));
				}
			});

		hideAllPanels();
		onSongsClick(null);

		// Notification setup
		notifManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
		createNotificationChannel();
		registerNotifReceiver();
	}

	void hideAllPanels() {
		listSongs.setVisibility(View.GONE);
		findViewById(R.id.playlistPanel).setVisibility(View.GONE);
		listFolders.setVisibility(View.GONE);
		listArtists.setVisibility(View.GONE);
		listFavorites.setVisibility(View.GONE);
		searchView.setQuery("", false);
		searchView.clearFocus();
	}

	public void onSongsClick(View v) {
		setButtonColor(btnSongs);
		hideAllPanels();
		txtTitle.setText("All Songs");
		listSongs.setVisibility(View.VISIBLE);
		loadSongs();
	}

	public void onPlaylistClick(View v) {
		setButtonColor(btnPlaylist);
		hideAllPanels();
		txtTitle.setText("Playlists");
		findViewById(R.id.playlistPanel).setVisibility(View.VISIBLE);
		loadPlaylists();
	}

	public void onFolderClick(View v) {
		setButtonColor(btnFolder);
		hideAllPanels();
		txtTitle.setText("Folders");
		listFolders.setVisibility(View.VISIBLE);
		loadFolders();
	}

	public void onFavoritesClick(View v) {
		setButtonColor(btnFavorites);
		hideAllPanels();
		txtTitle.setText("Favorites");
		listFavorites.setVisibility(View.VISIBLE);
		loadFavoritesList();
	}

	public void onArtistsClick(View v) {
		setButtonColor(btnArtists);
		hideAllPanels();
		txtTitle.setText("Artists");
		listArtists.setVisibility(View.VISIBLE);
		loadArtists();
	}

	public void onAlbumsClick(View v) {
		setButtonColor(btnAlbums);
		hideAllPanels();
		Toast.makeText(this, "Albums coming soon", Toast.LENGTH_SHORT).show();
	}

	public void onMenuClick(View v) {
		PopupMenu popup = new PopupMenu(this, v);
		popup.getMenu().add(0, 1, 0, "Settings");
		popup.getMenu().add(0, 2, 0, "About");
		popup.getMenu().add(0, 3, 0, "Exit");
		popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
				@Override
				public boolean onMenuItemClick(MenuItem item) {
					switch (item.getItemId()) {
						case 1:
							Toast.makeText(MainActivity.this, "Settings coming soon", Toast.LENGTH_SHORT).show();
							return true;
						case 2:
							new AlertDialog.Builder(MainActivity.this)
								.setTitle("SparkNova Music")
								.setMessage("Version 1.0\nBuilt with Android")
								.setPositiveButton("OK", null)
								.show();
							return true;
						case 3:
							if (mediaPlayer != null) {
								mediaPlayer.stop();
								mediaPlayer.release();
							}
							finish();
							return true;
						default: return false;
					}
				}
			});
		popup.show();
	}

	private void setButtonColor(Button activeBtn) {
		int blue = 0xFF2196F3;
		int darkBlue = 0xFF1976D2;
		btnSongs.setBackgroundColor(blue);
		btnPlaylist.setBackgroundColor(blue);
		btnFolder.setBackgroundColor(blue);
		btnFavorites.setBackgroundColor(blue);
		btnAlbums.setBackgroundColor(blue);
		btnArtists.setBackgroundColor(blue);
		if (activeBtn != null) activeBtn.setBackgroundColor(darkBlue);
	}

	private void filterSongs(String text) {
		filteredSongList.clear();
		filteredSongPaths.clear();
		if (text.isEmpty()) {
			filteredSongList.addAll(currentSongList);
			filteredSongPaths.addAll(currentSongPaths);
		} else {
			String lowerText = text.toLowerCase();
			for (int i = 0; i < currentSongList.size(); i++) {
				if (currentSongList.get(i).toLowerCase().contains(lowerText)) {
					filteredSongList.add(currentSongList.get(i));
					filteredSongPaths.add(currentSongPaths.get(i));
				}
			}
		}
		adapter.notifyDataSetChanged();
	}

	private void loadSongs() {
		songList.clear();
		songPaths.clear();
		Cursor cursor = getContentResolver().query(
			MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
			new String[]{MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.DATA},
			MediaStore.Audio.Media.IS_MUSIC + "!= 0",
			null,
			MediaStore.Audio.Media.TITLE + " ASC"
		);
		if (cursor != null) {
			while (cursor.moveToNext()) {
				songList.add(cursor.getString(0));
				songPaths.add(cursor.getString(1));
			}
			cursor.close();
		}
		currentSongList.clear();
		currentSongPaths.clear();
		currentSongList.addAll(songList);
		currentSongPaths.addAll(songPaths);
		filterSongs("");
	}

	private void loadFolders() {
		folderList.clear();
		HashSet<String> folders = new HashSet<String>();
		for (String path : songPaths) {
			File f = new File(path);
			String parent = f.getParent();
			if (parent != null) folders.add(parent);
		}
		folderList.addAll(folders);
		folderAdapter.notifyDataSetChanged();
	}

	private void loadSongsFromFolder(String folderPath) {
		currentSongList.clear();
		currentSongPaths.clear();
		for (int i = 0; i < songPaths.size(); i++) {
			if (songPaths.get(i).startsWith(folderPath)) {
				currentSongList.add(songList.get(i));
				currentSongPaths.add(songPaths.get(i));
			}
		}
		hideAllPanels();
		txtTitle.setText(new File(folderPath).getName());
		listSongs.setVisibility(View.VISIBLE);
		filterSongs("");
	}

	private void loadArtists() {
		artistList.clear();
		Cursor cursor = getContentResolver().query(
			MediaStore.Audio.Artists.EXTERNAL_CONTENT_URI,
			new String[]{MediaStore.Audio.Artists.ARTIST},
			null, null, MediaStore.Audio.Artists.ARTIST + " ASC"
		);
		if (cursor != null) {
			while (cursor.moveToNext()) {
				String artist = cursor.getString(0);
				if (artist != null && !artist.equals("<unknown>")) artistList.add(artist);
			}
			cursor.close();
		}
		artistAdapter.notifyDataSetChanged();
	}

	private void loadSongsByArtist(String artist) {
		currentSongList.clear();
		currentSongPaths.clear();
		Cursor cursor = getContentResolver().query(
			MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
			new String[]{MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.DATA},
			MediaStore.Audio.Media.ARTIST + "=?",
			new String[]{artist},
			MediaStore.Audio.Media.TITLE + " ASC"
		);
		if (cursor != null) {
			while (cursor.moveToNext()) {
				currentSongList.add(cursor.getString(0));
				currentSongPaths.add(cursor.getString(1));
			}
			cursor.close();
		}
		hideAllPanels();
		txtTitle.setText(artist);
		listSongs.setVisibility(View.VISIBLE);
		filterSongs("");
	}

	private void loadFavoritesList() {
		favoriteList.clear();
		currentSongList.clear();
		currentSongPaths.clear();
		for (String path : favoritePaths) {
			int idx = songPaths.indexOf(path);
			if (idx != -1) {
				favoriteList.add("★ " + songList.get(idx));
				currentSongList.add(songList.get(idx));
				currentSongPaths.add(path);
			}
		}
		favoriteAdapter.notifyDataSetChanged();
		filterSongs("");
	}

	void toggleFavorite(String path) {
		if (favoritePaths.contains(path)) {
			favoritePaths.remove(path);
			Toast.makeText(this, "Removed from favorites", Toast.LENGTH_SHORT).show();
		} else {
			favoritePaths.add(path);
			Toast.makeText(this, "Added to favorites", Toast.LENGTH_SHORT).show();
		}
		saveFavorites();
	}

	void saveFavorites() {
		String data = "";
		for (String p : favoritePaths) data += p + "|";
		getSharedPreferences("data", 0).edit().putString("favorites", data).apply();
	}

	void loadFavorites() {
		favoritePaths.clear();
		String data = getSharedPreferences("data", 0).getString("favorites", "");
		if (!data.equals("")) {
			for (String p : data.split("\\|")) {
				if (!p.equals("")) favoritePaths.add(p);
			}
		}
	}

	void savePlaylistsMap() {
		String data = "";
		for (String name : playlistsMap.keySet()) {
			data += name + "=>";
			for (String s : playlistsMap.get(name)) data += s + "|";
			data += ";";
		}
		getSharedPreferences("data", 0).edit().putString("playlistsmap", data).apply();
	}

	void loadPlaylistsMap() {
		playlistsMap.clear();
		String data = getSharedPreferences("data", 0).getString("playlistsmap", "");
		if (!data.equals("")) {
			for (String pl : data.split(";")) {
				if (pl.contains("=>")) {
					String[] parts = pl.split("=>");
					String name = parts[0];
					ArrayList<String> songs = new ArrayList<String>();
					if (parts.length > 1) {
						for (String p : parts[1].split("\\|")) {
							if (!p.equals("")) songs.add(p);
						}
					}
					playlistsMap.put(name, songs);
				}
			}
		}
	}

	void loadSongsFromPlaylist(String name) {
		currentSongList.clear();
		currentSongPaths.clear();
		ArrayList<String> paths = playlistsMap.get(name);
		if (paths != null) {
			for (String path : paths) {
				int idx = songPaths.indexOf(path);
				if (idx != -1) {
					currentSongList.add(songList.get(idx));
					currentSongPaths.add(path);
				}
			}
		}
		hideAllPanels();
		txtTitle.setText(name);
		listSongs.setVisibility(View.VISIBLE);
		filterSongs("");
	}

	void showSongOptions(final int position) {
		final String path = filteredSongPaths.get(position);
		final String title = filteredSongList.get(position);
		String favText = favoritePaths.contains(path) ? "Remove from Favorites" : "Add to Favorites";
		new AlertDialog.Builder(this)
			.setTitle(title)
			.setItems(new String[]{favText, "Add to Playlist"}, new DialogInterface.OnClickListener() {
				public void onClick(DialogInterface dialog, int which) {
					if (which == 0) toggleFavorite(path);
					else addToPlaylistDialog(path);
				}
			}).show();
	}

	void addToPlaylistDialog(final String songPath) {
		if (playlistNames.size() == 0) {
			Toast.makeText(this, "Create a playlist first", Toast.LENGTH_SHORT).show();
			return;
		}
		new AlertDialog.Builder(this)
			.setTitle("Add to Playlist")
			.setItems(playlistNames.toArray(new String[0]), new DialogInterface.OnClickListener() {
				public void onClick(DialogInterface dialog, int which) {
					String plName = playlistNames.get(which);
					ArrayList<String> songs = playlistsMap.get(plName);
					if (songs == null) songs = new ArrayList<String>();
					if (!songs.contains(songPath)) {
						songs.add(songPath);
						playlistsMap.put(plName, songs);
						savePlaylistsMap();
						Toast.makeText(MainActivity.this, "Added to " + plName, Toast.LENGTH_SHORT).show();
					}
				}
			}).show();
	}

	// ===================== NOW PLAYING FUNCTIONS =====================

	private void playSong(int position) {
		if (position < 0 || position >= filteredSongPaths.size()) return;
		currentIndex = position;
		stopSeekUpdater();
		if (mediaPlayer != null) {
			mediaPlayer.stop();
			mediaPlayer.release();
		}
		mediaPlayer = new MediaPlayer();
		try {
			String path = filteredSongPaths.get(position);
			mediaPlayer.setDataSource(path);
			mediaPlayer.prepare();
			audioManager.requestAudioFocus(audioFocusListener,
										   AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
			mediaPlayer.start();
			showNowPlaying(position);
			startSeekUpdater();
			mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
					@Override
					public void onCompletion(MediaPlayer mp) {
						if (isLooping) {
							playSong(currentIndex);
						} else if (isShuffling) {
							playSong((int)(Math.random() * filteredSongPaths.size()));
						} else {
							int next = currentIndex + 1;
							if (next < filteredSongPaths.size()) {
								playSong(next);
							} else {
								btnPlayPause.setText("\u25B6");
								miniPlayPauseBtn.setText("\u25B6");
								stopSeekUpdater();
							}
						}
					}
				});
		} catch (Exception e) {
			e.printStackTrace();
			Toast.makeText(this, "Can't play song", Toast.LENGTH_SHORT).show();
		}
	}

	private void showNowPlaying(int position) {
		String title = filteredSongList.get(position);
		String path = filteredSongPaths.get(position);

		// Show now playing screen
		nowPlayingLayout.setVisibility(View.VISIBLE);
		findViewById(R.id.libraryArea).setVisibility(View.GONE);
		findViewById(R.id.searchContainer).setVisibility(View.GONE);
		findViewById(R.id.btnMenu).setVisibility(View.GONE);

		// Show mini player with song info
		miniPlayer.setVisibility(View.VISIBLE);
		miniSongTitle.setText(title);
		miniPlayPauseBtn.setText("\u23F8");

		// Song info
		txtSongTitle.setText(title);
		notifTitle = title;

		try {
			MediaMetadataRetriever mmr = new MediaMetadataRetriever();
			mmr.setDataSource(path);
			String artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
			String album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);
			if (artist == null) artist = "Unknown Artist";
			if (album == null) album = "Unknown Album";
			notifArtist = artist;
			txtArtistAlbum.setText(artist + " \u2022 " + album);
			miniArtistName.setText(artist);

			byte[] art = mmr.getEmbeddedPicture();
			if (art != null) {
				android.graphics.Bitmap bmp = BitmapFactory.decodeByteArray(art, 0, art.length);
				imgAlbumArt.setImageBitmap(bmp);
				miniAlbumArt.setImageBitmap(bmp);
			} else {
				imgAlbumArt.setImageResource(android.R.drawable.ic_media_play);
				miniAlbumArt.setImageResource(android.R.drawable.ic_media_play);
			}
			mmr.release();
		} catch (Exception e) {
			notifArtist = "Unknown Artist";
			txtArtistAlbum.setText("Unknown Artist \u2022 Unknown Album");
			miniArtistName.setText("Unknown Artist");
			imgAlbumArt.setImageResource(android.R.drawable.ic_media_play);
			miniAlbumArt.setImageResource(android.R.drawable.ic_media_play);
		}

		seekBar.setMax(mediaPlayer.getDuration());
		seekBar.setProgress(0);
		txtTotalTime.setText(formatTime(mediaPlayer.getDuration()));
		txtCurrentTime.setText("0:00");
		btnPlayPause.setText("\u23F8");
		showMusicNotification(notifTitle, notifArtist);
	}

	// Mini player tap - toggles now playing screen on/off
	public void onMiniPlayerClick(View v) {
		if (nowPlayingLayout.getVisibility() == View.VISIBLE) {
			nowPlayingLayout.setVisibility(View.GONE);
			findViewById(R.id.libraryArea).setVisibility(View.VISIBLE);
			findViewById(R.id.searchContainer).setVisibility(View.VISIBLE);
			findViewById(R.id.btnMenu).setVisibility(View.VISIBLE);
		} else {
			nowPlayingLayout.setVisibility(View.VISIBLE);
			findViewById(R.id.libraryArea).setVisibility(View.GONE);
			findViewById(R.id.searchContainer).setVisibility(View.GONE);
			findViewById(R.id.btnMenu).setVisibility(View.GONE);
		}
	}

	// Mini play/pause button
	public void onMiniPlayPauseClick(View v) {
		if (mediaPlayer == null) return;
		if (mediaPlayer.isPlaying()) {
			mediaPlayer.pause();
			btnPlayPause.setText("\u25B6");
			miniPlayPauseBtn.setText("\u25B6");
			stopSeekUpdater();
		} else {
			mediaPlayer.start();
			btnPlayPause.setText("\u23F8");
			miniPlayPauseBtn.setText("\u23F8");
			startSeekUpdater();
		}
		showMusicNotification(notifTitle, notifArtist);
	}

	// Back button inside now playing - hides screen but keeps mini player
	public void onBackLibraryClick(View v) {
		nowPlayingLayout.setVisibility(View.GONE);
		findViewById(R.id.libraryArea).setVisibility(View.VISIBLE);
		findViewById(R.id.searchContainer).setVisibility(View.VISIBLE);
		findViewById(R.id.btnMenu).setVisibility(View.VISIBLE);
	}

	@Override
	public void onBackPressed() {
		if (nowPlayingLayout != null && nowPlayingLayout.getVisibility() == View.VISIBLE) {
			onBackLibraryClick(null);
		} else {
			super.onBackPressed();
		}
	}

	public void onPlayPauseClick(View v) {
		if (mediaPlayer == null) return;
		if (mediaPlayer.isPlaying()) {
			mediaPlayer.pause();
			btnPlayPause.setText("\u25B6");
			miniPlayPauseBtn.setText("\u25B6");
			stopSeekUpdater();
		} else {
			audioManager.requestAudioFocus(audioFocusListener,
										   AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
			mediaPlayer.start();
			btnPlayPause.setText("\u23F8");
			miniPlayPauseBtn.setText("\u23F8");
			startSeekUpdater();
		}
		showMusicNotification(notifTitle, notifArtist);
	}

	public void onNextClick(View v) {
		if (filteredSongPaths.isEmpty()) return;
		int next = isShuffling ? (int)(Math.random() * filteredSongPaths.size()) : currentIndex + 1;
		if (next >= filteredSongPaths.size()) next = 0;
		playSong(next);
	}

	public void onPrevClick(View v) {
		if (filteredSongPaths.isEmpty()) return;
		if (mediaPlayer != null && mediaPlayer.getCurrentPosition() > 3000) {
			mediaPlayer.seekTo(0);
			return;
		}
		int prev = isShuffling ? (int)(Math.random() * filteredSongPaths.size()) : currentIndex - 1;
		if (prev < 0) prev = filteredSongPaths.size() - 1;
		playSong(prev);
	}

	public void onLoopClick(View v) {
		isLooping = !isLooping;
		btnLoop.setTextColor(isLooping ? 0xFF2196F3 : 0xFFAAAAAA);
		Toast.makeText(this, isLooping ? "Loop ON" : "Loop OFF", Toast.LENGTH_SHORT).show();
	}

	public void onShuffleClick(View v) {
		isShuffling = !isShuffling;
		btnShuffle.setTextColor(isShuffling ? 0xFF2196F3 : 0xFFAAAAAA);
		Toast.makeText(this, isShuffling ? "Shuffle ON" : "Shuffle OFF", Toast.LENGTH_SHORT).show();
	}

	private void startSeekUpdater() {
		seekUpdater = new Runnable() {
			@Override
			public void run() {
				if (mediaPlayer != null && mediaPlayer.isPlaying()) {
					int pos = mediaPlayer.getCurrentPosition();
					seekBar.setProgress(pos);
					txtCurrentTime.setText(formatTime(pos));
					showMusicNotification(notifTitle, notifArtist);
					seekHandler.postDelayed(this, 500);
				}
			}
		};
		seekHandler.post(seekUpdater);
	}

	private void stopSeekUpdater() {
		if (seekUpdater != null) seekHandler.removeCallbacks(seekUpdater);
	}

	private String formatTime(int ms) {
		int secs = ms / 1000;
		return (secs / 60) + ":" + String.format("%02d", secs % 60);
	}

	// ===================== END NOW PLAYING FUNCTIONS =====================

	// ===================== NOTIFICATION FUNCTIONS =====================

	private void createNotificationChannel() {
		if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
			NotificationChannel ch = new NotificationChannel(
				CHANNEL_ID, "SparkNova Music", NotificationManager.IMPORTANCE_LOW);
			ch.setDescription("Music playback controls");
			notifManager.createNotificationChannel(ch);
		}
	}

	private void registerNotifReceiver() {
		notifReceiver = new BroadcastReceiver() {
			@Override
			public void onReceive(Context ctx, Intent intent) {
				String action = intent.getAction();
				if (ACTION_PLAY_PAUSE.equals(action)) {
					onPlayPauseClick(null);
				} else if (ACTION_NEXT.equals(action)) {
					onNextClick(null);
				} else if (ACTION_PREV.equals(action)) {
					onPrevClick(null);
				}
			}
		};
		IntentFilter filter = new IntentFilter();
		filter.addAction(ACTION_PLAY_PAUSE);
		filter.addAction(ACTION_NEXT);
		filter.addAction(ACTION_PREV);
		registerReceiver(notifReceiver, filter);
	}

	private void showMusicNotification(String title, String artist) {
		// Tap notification to open app
		Intent openApp = new Intent(this, MainActivity.class);
		openApp.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
		PendingIntent openPi = PendingIntent.getActivity(this, 0, openApp,
														 PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

		PendingIntent prevPi = PendingIntent.getBroadcast(this, 1,
														  new Intent(ACTION_PREV),
														  PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
		PendingIntent ppPi = PendingIntent.getBroadcast(this, 2,
														new Intent(ACTION_PLAY_PAUSE),
														PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
		PendingIntent nextPi = PendingIntent.getBroadcast(this, 3,
														  new Intent(ACTION_NEXT),
														  PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

		boolean playing = mediaPlayer != null && mediaPlayer.isPlaying();
		int currentPos = mediaPlayer != null ? mediaPlayer.getCurrentPosition() : 0;
		int duration   = mediaPlayer != null ? mediaPlayer.getDuration() : 0;
		int ppIcon = playing ? android.R.drawable.ic_media_pause
			: android.R.drawable.ic_media_play;

		// Time text e.g. "1:23 / 3:45"
		String timeText = formatTime(currentPos) + " / " + formatTime(duration);

		Notification notif = new Notification.Builder(this, CHANNEL_ID)
			.setSmallIcon(android.R.drawable.ic_media_play)
			.setContentTitle(title)
			.setContentText(artist)
			.setSubText(timeText)
			.setContentIntent(openPi)
			.setOngoing(playing)
			.setVisibility(Notification.VISIBILITY_PUBLIC)
			.setProgress(duration, currentPos, false)
			.addAction(android.R.drawable.ic_media_previous, "Prev", prevPi)
			.addAction(ppIcon, playing ? "Pause" : "Play", ppPi)
			.addAction(android.R.drawable.ic_media_next, "Next", nextPi)
			.setStyle(new Notification.MediaStyle()
					  .setShowActionsInCompactView(0, 1, 2))
			.build();

		notifManager.notify(NOTIF_ID, notif);
	}

	// ===================== END NOTIFICATION FUNCTIONS =====================

	public void createPlaylist(View v) {
		final EditText input = new EditText(this);
		input.setHint("Playlist name");
		new AlertDialog.Builder(this)
			.setTitle("New Playlist")
			.setView(input)
			.setPositiveButton("OK", new DialogInterface.OnClickListener() {
				public void onClick(DialogInterface d, int i) {
					String name = input.getText().toString().trim();
					if (name.isEmpty()) return;
					if (!playlistNames.contains(name)) {
						playlistNames.add(name);
						playlistsMap.put(name, new ArrayList<String>());
						savePlaylists();
						savePlaylistsMap();
						playlistAdapter.notifyDataSetChanged();
						updateEmpty();
					}
				}
			})
			.setNegativeButton("Cancel", null)
			.show();
	}

	void savePlaylists() {
		String data = "";
		for (int i = 0; i < playlistNames.size(); i++) data += playlistNames.get(i) + ",";
		getSharedPreferences("data", 0).edit().putString("playlists", data).apply();
	}

	void loadPlaylists() {
		playlistNames.clear();
		String data = getSharedPreferences("data", 0).getString("playlists", "");
		if (!data.equals("")) {
			for (String n : data.split(",")) {
				if (!n.equals("")) playlistNames.add(n);
			}
		}
		if (playlistAdapter != null) playlistAdapter.notifyDataSetChanged();
		updateEmpty();
	}

	void updateEmpty() {
		if (txtEmptyPlaylist != null)
			txtEmptyPlaylist.setVisibility(playlistNames.size() == 0 ? View.VISIBLE : View.GONE);
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
		if (requestCode == 1) {
			boolean granted = false;
			for (int i = 0; i < grantResults.length; i++) {
				if (grantResults[i] == PackageManager.PERMISSION_GRANTED) {
					granted = true;
					break;
				}
			}
			if (granted) {
				loadSongs();
			}
		}
	}

	@Override
	protected void onDestroy() {
		super.onDestroy();
		stopSeekUpdater();
		if (audioManager != null) audioManager.abandonAudioFocus(audioFocusListener);
		if (notifReceiver != null) unregisterReceiver(notifReceiver);
		if (notifManager != null) notifManager.cancel(NOTIF_ID);
		if (mediaPlayer != null) {
			mediaPlayer.release();
			mediaPlayer = null;
		}
	}
}

