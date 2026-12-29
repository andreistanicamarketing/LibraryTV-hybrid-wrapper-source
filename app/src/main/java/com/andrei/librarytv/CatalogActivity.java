package com.andrei.librarytv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public class CatalogActivity extends Activity {
    static class Item {
        String title, url, poster, description, category;
        Item(String t,String u,String p,String d,String c){title=t;url=u;poster=p;description=d;category=c;}
    }
    private final List<Item> all = new ArrayList<>();
    private final List<Item> shown = new ArrayList<>();
    private GridView grid;
    private TextView status;
    private EditText search;
    private SharedPreferences prefs;
    private boolean favoritesOnly=false;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Map<String,Bitmap> posterCache = new ConcurrentHashMap<>();

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("library",MODE_PRIVATE);
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(36),dp(24),dp(36),dp(24)); root.setBackgroundColor(Color.rgb(11,15,25));
        LinearLayout top=new LinearLayout(this); top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=new TextView(this); title.setText("Library TV"); title.setTextColor(Color.WHITE); title.setTextSize(30); title.setTypeface(null,1);
        top.addView(title,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        Button config=button("Configura libreria"); config.setOnClickListener(v->showConfig());
        Button add=button("Aggiungi video"); add.setOnClickListener(v->showAdd());
        Button fav=button("Preferiti"); fav.setOnClickListener(v->{favoritesOnly=!favoritesOnly; fav.setText(favoritesOnly?"Tutti":"Preferiti"); applyFilter();});
        top.addView(config); top.addView(add); top.addView(fav); root.addView(top);
        search=new EditText(this); search.setHint("Cerca nella libreria…"); search.setTextColor(Color.WHITE); search.setHintTextColor(Color.LTGRAY);
        search.setSingleLine(true); search.setBackground(bg(Color.rgb(28,34,52),10,Color.rgb(70,80,110)));
        search.setPadding(dp(16),dp(10),dp(16),dp(10));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(52)); sp.topMargin=dp(14); sp.bottomMargin=dp(8);
        root.addView(search,sp);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){} public void onTextChanged(CharSequence s,int a,int b,int c){applyFilter();} public void afterTextChanged(Editable e){}});
        status=new TextView(this); status.setTextColor(Color.rgb(190,198,215)); status.setTextSize(15); root.addView(status);
        grid=new GridView(this); grid.setNumColumns(4); grid.setHorizontalSpacing(dp(16)); grid.setVerticalSpacing(dp(16));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH); grid.setPadding(0,dp(12),0,dp(20)); grid.setClipToPadding(false);
        root.addView(grid,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p,v,pos,id)->play(shown.get(pos)));
        grid.setOnItemLongClickListener((p,v,pos,id)->{toggleFavorite(shown.get(pos)); return true;});
        setContentView(root);
        loadSavedSingles();
        String catalog=prefs.getString("catalog_url","");
        if(catalog!=null && !catalog.isEmpty()) loadCatalog(catalog); else { addDemo(); status.setText("Premi “Configura libreria” e inserisci l'indirizzo del tuo catalogo JSON o playlist M3U. Tieni premuto OK su un titolo per aggiungerlo ai preferiti."); applyFilter(); }
    }
    private Button button(String text){Button b=new Button(this); b.setText(text); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setBackground(bg(Color.rgb(229,9,20),10,Color.TRANSPARENT)); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,dp(48)); p.leftMargin=dp(10); b.setLayoutParams(p); b.setPadding(dp(18),0,dp(18),0); return b;}
    private GradientDrawable bg(int color,int radius,int stroke){GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius)); if(stroke!=Color.TRANSPARENT)g.setStroke(dp(1),stroke); return g;}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}

    private final BaseAdapter adapter=new BaseAdapter(){
        public int getCount(){return shown.size();}
        public Object getItem(int p){return shown.get(p);}
        public long getItemId(int p){return p;}
        public View getView(int pos,View convert,ViewGroup parent){
            LinearLayout card;
            ImageView img; TextView t,d;
            if(convert==null){
                card=new LinearLayout(CatalogActivity.this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(10),dp(10),dp(10),dp(12));
                card.setFocusable(true); card.setFocusableInTouchMode(true);
                img=new ImageView(CatalogActivity.this); img.setScaleType(ImageView.ScaleType.CENTER_CROP); img.setBackgroundColor(Color.rgb(32,39,61));
                card.addView(img,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(150)));
                t=new TextView(CatalogActivity.this); t.setTextColor(Color.WHITE); t.setTextSize(17); t.setTypeface(null,1); t.setMaxLines(2); t.setPadding(0,dp(9),0,0); card.addView(t);
                d=new TextView(CatalogActivity.this); d.setTextColor(Color.rgb(175,184,204)); d.setTextSize(13); d.setMaxLines(2); card.addView(d);
                card.setTag(new Object[]{img,t,d});
            } else {card=(LinearLayout)convert; Object[] h=(Object[])card.getTag(); img=(ImageView)h[0]; t=(TextView)h[1]; d=(TextView)h[2];}
            Item it=shown.get(pos);
            boolean fav=isFavorite(it);
            t.setText((fav?"★ ":"")+it.title);
            d.setText(it.category!=null&&!it.category.isEmpty()?it.category:(it.description==null?"":it.description));
            card.setBackground(bg(Color.rgb(20,26,42),14,card.hasFocus()?Color.WHITE:Color.rgb(45,54,80)));
            card.setOnFocusChangeListener((v,has)->v.setBackground(bg(Color.rgb(20,26,42),14,has?Color.WHITE:Color.rgb(45,54,80))));
            img.setImageBitmap(null); img.setTag(it.poster);
            if(it.poster!=null&&!it.poster.isEmpty()){
                Bitmap cached=posterCache.get(it.poster);
                if(cached!=null) img.setImageBitmap(cached);
                else pool.execute(()->{Bitmap bmp=downloadBitmap(it.poster); if(bmp!=null){posterCache.put(it.poster,bmp); runOnUiThread(()->{if(it.poster.equals(img.getTag()))img.setImageBitmap(bmp);});}});
            }
            return card;
        }
    };

    private Bitmap downloadBitmap(String u){try{HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection(); c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setRequestProperty("User-Agent","LibraryTV/1.0"); try(InputStream in=c.getInputStream()){return BitmapFactory.decodeStream(in);}}catch(Exception e){return null;}}
    private void applyFilter(){
        String q=search==null?"":search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for(Item it:all){ if(favoritesOnly&&!isFavorite(it))continue; String hay=(it.title+" "+it.category+" "+it.description).toLowerCase(Locale.ROOT); if(q.isEmpty()||hay.contains(q))shown.add(it); }
        adapter.notifyDataSetChanged();
        if(!shown.isEmpty()) grid.setSelection(0);
    }
    private boolean isFavorite(Item it){return prefs.getBoolean("fav_"+it.url.hashCode(),false);}
    private void toggleFavorite(Item it){boolean now=!isFavorite(it); prefs.edit().putBoolean("fav_"+it.url.hashCode(),now).apply(); Toast.makeText(this,now?"Aggiunto ai preferiti":"Rimosso dai preferiti",Toast.LENGTH_SHORT).show(); applyFilter();}
    private void play(Item it){Intent i=new Intent(this,PlayerActivity.class); i.putExtra("url",it.url); i.putExtra("title",it.title); startActivity(i);}

    private void showConfig(){
        EditText input=new EditText(this); input.setHint("https://tuosito.it/catalogo.json oppure playlist.m3u"); input.setText(prefs.getString("catalog_url","")); input.setSingleLine(false);
        new AlertDialog.Builder(this).setTitle("Indirizzo libreria personale")
            .setMessage("Inserisci l'URL del tuo catalogo JSON o di una playlist M3U/M3U8. Il link resta salvato solo su questa Fire TV.")
            .setView(input).setPositiveButton("Carica",(d,w)->{String u=input.getText().toString().trim(); prefs.edit().putString("catalog_url",u).apply(); if(!u.isEmpty())loadCatalog(u);})
            .setNegativeButton("Annulla",null).show();
    }
    private void showAdd(){
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(20),dp(8),dp(20),0);
        EditText name=new EditText(this); name.setHint("Titolo"); EditText url=new EditText(this); url.setHint("URL video MP4, MKV, HLS, DASH…");
        box.addView(name); box.addView(url);
        new AlertDialog.Builder(this).setTitle("Aggiungi un video").setView(box)
            .setPositiveButton("Aggiungi",(d,w)->{String u=url.getText().toString().trim(); if(u.isEmpty())return; String t=name.getText().toString().trim(); if(t.isEmpty())t=fileTitle(u); Item it=new Item(t,u,"","","Video personale"); all.add(0,it); saveSingle(it); applyFilter(); status.setText(all.size()+" contenuti nella libreria");})
            .setNegativeButton("Annulla",null).show();
    }
    private void saveSingle(Item it){
        try{JSONArray arr=new JSONArray(prefs.getString("singles","[]")); JSONObject o=new JSONObject(); o.put("title",it.title); o.put("url",it.url); arr.put(o); prefs.edit().putString("singles",arr.toString()).apply();}catch(Exception ignored){}
    }
    private void loadSavedSingles(){
        try{JSONArray arr=new JSONArray(prefs.getString("singles","[]")); for(int i=0;i<arr.length();i++){JSONObject o=arr.getJSONObject(i); all.add(new Item(o.optString("title","Video"),o.optString("url"),"","","Video personale"));}}catch(Exception ignored){}
    }
    private void addDemo(){
        all.add(new Item("Video di prova — Big Buck Bunny","https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4","https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg","Contenuto dimostrativo per provare il lettore","Demo"));
    }
    private void loadCatalog(String catalogUrl){
        status.setText("Caricamento libreria…");
        pool.execute(()->{
            try{
                String text=fetch(catalogUrl);
                List<Item> parsed=parseCatalog(text,catalogUrl);
                runOnUiThread(()->{
                    // Keep manually added videos, replace catalog/demo items.
                    List<Item> manual=new ArrayList<>(); for(Item it:all) if("Video personale".equals(it.category))manual.add(it);
                    all.clear(); all.addAll(manual); all.addAll(parsed);
                    status.setText(parsed.size()+" contenuti caricati. Tieni premuto OK per i preferiti.");
                    applyFilter(); grid.requestFocus();
                });
            }catch(Exception e){runOnUiThread(()->status.setText("Non riesco a leggere la libreria: "+e.getMessage()+"  Controlla URL e formato JSON/M3U."));}
        });
    }
    private String fetch(String u)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection(); c.setConnectTimeout(12000); c.setReadTimeout(20000); c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent","LibraryTV/1.0"); c.setRequestProperty("Accept","application/json,text/plain,*/*");
        int code=c.getResponseCode(); if(code<200||code>=300)throw new Exception("HTTP "+code);
        StringBuilder sb=new StringBuilder(); try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),StandardCharsets.UTF_8))){String line; while((line=r.readLine())!=null)sb.append(line).append('\n');}
        return sb.toString();
    }
    private List<Item> parseCatalog(String text,String base)throws Exception{
        String trimmed=text.trim(); List<Item> out=new ArrayList<>();
        if(trimmed.startsWith("{")||trimmed.startsWith("[")){
            JSONArray arr;
            if(trimmed.startsWith("[")) arr=new JSONArray(trimmed);
            else {JSONObject root=new JSONObject(trimmed); arr=root.optJSONArray("items"); if(arr==null)arr=root.optJSONArray("videos"); if(arr==null)arr=root.optJSONArray("movies"); if(arr==null)throw new Exception("JSON senza array items/videos/movies");}
            for(int i=0;i<arr.length();i++){JSONObject o=arr.getJSONObject(i);
                String url=first(o,"url","video","stream","file","src"); if(url.isEmpty())continue;
                String title=first(o,"title","name"); if(title.isEmpty())title=fileTitle(url);
                out.add(new Item(title,resolve(base,url),resolve(base,first(o,"poster","image","thumbnail","cover")),first(o,"description","plot","overview"),first(o,"category","genre","type")));
            }
        } else {
            String pendingTitle=null,pendingPoster="",pendingGroup="";
            for(String raw:text.split("\\r?\\n")){
                String line=raw.trim(); if(line.isEmpty())continue;
                if(line.startsWith("#EXTINF")){
                    int comma=line.lastIndexOf(','); pendingTitle=comma>=0?line.substring(comma+1).trim():"Video";
                    pendingPoster=attr(line,"tvg-logo"); pendingGroup=attr(line,"group-title");
                } else if(!line.startsWith("#")){
                    String title=pendingTitle==null?fileTitle(line):pendingTitle;
                    out.add(new Item(title,resolve(base,line),resolve(base,pendingPoster),"",pendingGroup));
                    pendingTitle=null; pendingPoster=""; pendingGroup="";
                }
            }
        }
        if(out.isEmpty())throw new Exception("nessun video trovato nel catalogo");
        return out;
    }
    private String attr(String line,String key){String needle=key+"=\""; int s=line.indexOf(needle); if(s<0)return ""; s+=needle.length(); int e=line.indexOf('"',s); return e>s?line.substring(s,e):"";}
    private String first(JSONObject o,String... keys){for(String k:keys){String v=o.optString(k,"").trim(); if(!v.isEmpty())return v;} return "";}
    private String resolve(String base,String value){if(value==null||value.isEmpty())return ""; try{return new URL(new URL(base),value).toString();}catch(Exception e){return value;}}
    private String fileTitle(String u){try{String p=new URL(u).getPath(); String f=p.substring(p.lastIndexOf('/')+1); return f.isEmpty()?"Video":f.replaceAll("\\.[A-Za-z0-9]+$","").replace('-',' ').replace('_',' ');}catch(Exception e){return "Video";}}
    @Override protected void onDestroy(){pool.shutdownNow(); super.onDestroy();}
}
