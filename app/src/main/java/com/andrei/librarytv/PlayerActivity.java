package com.andrei.librarytv;

import android.app.Activity;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    private PlayerView view;
    private String url;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs=getSharedPreferences("library",MODE_PRIVATE);
        url=getIntent().getStringExtra("url");
        String title=getIntent().getStringExtra("title");
        view=new PlayerView(this);
        view.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        view.setControllerShowTimeoutMs(4000);
        setContentView(view);
        player=new ExoPlayer.Builder(this).build();
        view.setPlayer(player);
        MediaItem item=new MediaItem.Builder().setUri(Uri.parse(url)).setMediaId(url).build();
        player.setMediaItem(item);
        long resume=prefs.getLong("pos_"+url.hashCode(),0);
        player.prepare();
        if(resume>10000) player.seekTo(resume);
        player.setPlayWhenReady(true);
        player.addListener(new Player.Listener(){
            @Override public void onPlayerError(PlaybackException e){
                Toast.makeText(PlayerActivity.this,"Impossibile riprodurre questo formato o link: "+e.getErrorCodeName(),Toast.LENGTH_LONG).show();
            }
            @Override public void onPlaybackStateChanged(int state){
                if(state==Player.STATE_ENDED) prefs.edit().remove("pos_"+url.hashCode()).apply();
            }
        });
        if(title!=null) Toast.makeText(this,title,Toast.LENGTH_SHORT).show();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getAction()==KeyEvent.ACTION_DOWN && player!=null){
            switch(e.getKeyCode()){
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_SPACE:
                    if(player.isPlaying())player.pause(); else player.play(); return true;
                case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                    player.seekTo(Math.min(player.getDuration(),player.getCurrentPosition()+30000)); return true;
                case KeyEvent.KEYCODE_MEDIA_REWIND:
                    player.seekTo(Math.max(0,player.getCurrentPosition()-10000)); return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
    private void savePosition(){
        if(player!=null&&url!=null){
            long pos=player.getCurrentPosition(), dur=player.getDuration();
            if(pos>10000 && (dur<=0 || pos<dur-10000)) prefs.edit().putLong("pos_"+url.hashCode(),pos).apply();
        }
    }
    @Override protected void onPause(){savePosition(); if(player!=null)player.pause(); super.onPause();}
    @Override protected void onDestroy(){savePosition(); if(view!=null)view.setPlayer(null); if(player!=null)player.release(); super.onDestroy();}
}
