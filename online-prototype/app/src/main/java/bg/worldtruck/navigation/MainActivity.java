package bg.worldtruck.navigation;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.*;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.widget.*;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.File;

public class MainActivity extends Activity implements LocationListener {
 MapView map;Marker gpsMarker,destMarker;Polyline line;TextView status,guide,metrics;EditText destination;
 LocationManager lm;Location fix;Geometry.Point target;Routing.Profile profile;
 Routing.Route route;boolean navigating=false,follow=true,busy=false,voice=false;int generation=0,seg=0,next=1,off=0,announced=-1;double progress=0;
 long lastRequest=0,lastSearch=0;TextToSpeech tts;ExecutorService executor=Executors.newSingleThreadExecutor();
 static final int GPS=10;
 final Handler watchdog=new Handler(Looper.getMainLooper()); boolean consent=false; boolean pendingStart=false,searching=false,calculating=false,gpsReady=false; final Runnable gpsWatch=new Runnable(){public void run(){if(navigating&&!fresh()){guide.setText("GPS сигналът е загубен — не следвай старата инструкция.");if(tts!=null)tts.stop();}watchdog.postDelayed(this,2000);}};
 @Override public void onCreate(Bundle b){super.onCreate(b);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  Configuration.getInstance().setUserAgentValue(Routing.AGENT);
  Configuration.getInstance().setOsmdroidBasePath(new File(getCacheDir(),"osm"));
  Configuration.getInstance().setOsmdroidTileCache(new File(getCacheDir(),"osm/tiles"));
  android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);
  try{profile=new Routing.Profile(Double.parseDouble(prefs.getString("h","4")),Double.parseDouble(prefs.getString("w","2.55")),Double.parseDouble(prefs.getString("l","16.5")),Double.parseDouble(prefs.getString("t","40")),Double.parseDouble(prefs.getString("a","11.5")),prefs.getInt("ax",5),prefs.getBoolean("adr",false));}catch(Exception e){profile=new Routing.Profile(4,2.55,16.5,40,11.5,5,false);}
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(8),dp(28),dp(8),dp(30));root.setBackgroundColor(0xff15202d);
  status=label("ALPHA • Само паралелни тестове. Спазвай пътните знаци.",14);root.addView(status);
  LinearLayout search=new LinearLayout(this);destination=new EditText(this);destination.setSingleLine(true);destination.setTextColor(Color.WHITE);destination.setHintTextColor(0xffaab7c4);destination.setHint("Адрес или 43.41, 24.62");search.addView(destination,new LinearLayout.LayoutParams(0,-2,1));search.addView(button("Търси",v->find()));root.addView(search);
  LinearLayout row=new LinearLayout(this);row.addView(button("Камион",v->editProfile()),new LinearLayout.LayoutParams(0,-2,1));row.addView(button("GPS",v->{follow=true;if(fix!=null)map.getController().animateTo(gp(point(fix)));else startGps();}),new LinearLayout.LayoutParams(0,-2,1));row.addView(button("Маршрут",v->calculate(false)),new LinearLayout.LayoutParams(0,-2,1));root.addView(row);
  guide=label("Избери крайна точка и провери профила.",20);root.addView(guide);metrics=label("",15);root.addView(metrics);
  map=new MapView(this);map.setTileSource(TileSourceFactory.MAPNIK);map.getOverlayManager().getTilesOverlay().setColorFilter(null);map.setMultiTouchControls(true);map.getController().setZoom(6.0);map.getController().setCenter(new GeoPoint(48,15));root.addView(map,new LinearLayout.LayoutParams(-1,0,1));
  MapEventsOverlay events=new MapEventsOverlay(new org.osmdroid.events.MapEventsReceiver(){public boolean singleTapConfirmedHelper(GeoPoint p){follow=false;return false;}public boolean longPressHelper(GeoPoint p){choose(new Geometry.Point(p.getLatitude(),p.getLongitude()),"Точка на картата");return true;}});map.getOverlays().add(events);
  LinearLayout controls=new LinearLayout(this);controls.addView(button("Старт",v->startNav()),new LinearLayout.LayoutParams(0,-2,1));controls.addView(button("Стоп",v->stopNav()),new LinearLayout.LayoutParams(0,-2,1));controls.addView(button("Нощ",v->{night=!night;map.getOverlayManager().getTilesOverlay().setColorFilter(night?TilesOverlay.INVERT_COLORS:null);}),new LinearLayout.LayoutParams(0,-2,1));root.addView(controls);
  TextView attribution=label("© OpenStreetMap contributors • Valhalla / FOSSGIS • тестови услуги",12);attribution.setOnClickListener(v->startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.openstreetmap.org/copyright"))));root.addView(attribution);setContentView(root);
  lm=(LocationManager)getSystemService(LOCATION_SERVICE);
  tts=new TextToSpeech(this,result->{if(result==TextToSpeech.SUCCESS){int code=tts.setLanguage(Locale.forLanguageTag("bg-BG"));voice=code>=TextToSpeech.LANG_AVAILABLE;if(!voice)status.setText("Няма български TTS глас. Текстовите инструкции остават.");}});
  new AlertDialog.Builder(this).setTitle("Диагностична версия").setMessage("Тестовите сървъри получават въведените адреси и координатите за маршрут. Не изпращай поверителни адреси. Данните за ограничения може да са непълни. Не използвай като единствена навигация. Настрой профила само в покой.").setPositiveButton("Разбирам",(d,w)->{consent=true;startGps();}).setNegativeButton("Изход",(d,w)->finish()).show();
 }
 boolean night=false;
 int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
 TextView label(String t,int size){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(Color.WHITE);v.setPadding(dp(4),dp(3),dp(4),dp(3));return v;}
 Button button(String t,View.OnClickListener l){Button b=new Button(this);b.setText(t);b.setAllCaps(false);b.setOnClickListener(l);return b;}
 GeoPoint gp(Geometry.Point p){return new GeoPoint(p.lat(),p.lon());}
 Geometry.Point point(Location l){return new Geometry.Point(l.getLatitude(),l.getLongitude());}
 boolean fresh(){return fix!=null&&fix.hasAccuracy()&&fix.getAccuracy()<=50&&SystemClock.elapsedRealtimeNanos()-fix.getElapsedRealtimeNanos()<15000000000L;}
 void startGps(){if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},GPS);return;}try{lm.removeUpdates(this);lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);gpsReady=false;status.setText("Очаква се точен GPS сигнал…");}catch(Exception e){status.setText("GPS: "+e.getMessage());}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==GPS&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGps();else status.setText("Необходимо е разрешение за точна позиция.");}
 @Override public void onLocationChanged(Location l){fix=l;if(fresh()&&!gpsReady){gpsReady=true;if(!busy&&!navigating)status.setText("GPS готов • точност "+Math.round(l.getAccuracy())+" m");if(pendingStart&&!busy){startNav();}}if(gpsMarker==null){gpsMarker=new Marker(map);gpsMarker.setTitle("GPS");gpsMarker.setAnchor(.5f,.5f);map.getOverlays().add(gpsMarker);}gpsMarker.setPosition(gp(point(l)));if(follow)map.getController().setCenter(gp(point(l)));map.invalidate();if(navigating&&route!=null)tick();else if(!busy)metrics.setText(String.format(Locale.US,"GPS ±%.0f m • %.0f km/h",l.getAccuracy(),l.getSpeed()*3.6));}
 @Override public void onProviderDisabled(String provider){fix=null;status.setText("GPS е изключен.");}
 @Override public void onProviderEnabled(String provider){}
 @Override public void onStatusChanged(String p,int s,Bundle b){}
 void editProfile(){if(navigating||busy){status.setText("Спри навигацията преди промяна на профила.");return;}
  LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(16),0,dp(16),0);String[] names={"Височина (m)","Ширина (m)","Дължина (m)","Общо тегло (t)","Макс. осово натоварване (t)","Брой оси"};
  double[] vals={profile.height(),profile.width(),profile.length(),profile.weight(),profile.axleLoad(),profile.axles()};EditText[] fields=new EditText[6];
  for(int i=0;i<6;i++){form.addView(label(names[i],14));fields[i]=new EditText(this);fields[i].setSingleLine(true);fields[i].setInputType(8194);fields[i].setText(i==5?Integer.toString(profile.axles()):Double.toString(vals[i]));form.addView(fields[i]);}
  CheckBox adr=new CheckBox(this);adr.setText("ADR / опасен товар (общ флаг)");adr.setChecked(profile.hazmat());form.addView(adr);ScrollView scroll=new ScrollView(this);scroll.addView(form);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Профил на композицията").setView(scroll).setPositiveButton("Запази",null).setNegativeButton("Отказ",null).create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{try{double[] n=new double[6];for(int i=0;i<6;i++)n[i]=Double.parseDouble(fields[i].getText().toString().replace(',','.'));if(n[5]!=(int)n[5])throw new IllegalArgumentException();profile=new Routing.Profile(n[0],n[1],n[2],n[3],n[4],(int)n[5],adr.isChecked());getPreferences(MODE_PRIVATE).edit().putString("h",""+n[0]).putString("w",""+n[1]).putString("l",""+n[2]).putString("t",""+n[3]).putString("a",""+n[4]).putInt("ax",(int)n[5]).putBoolean("adr",adr.isChecked()).apply();clearRoute();d.dismiss();status.setText("Профилът е запазен; изчисли нов маршрут.");}catch(Exception e){Toast.makeText(this,"Невалидни габарити",Toast.LENGTH_LONG).show();}}));d.show();
 }
 void choose(Geometry.Point p,String title){if(busy||navigating){status.setText("Спри текущия маршрут първо.");return;}target=p;clearRoute();if(destMarker!=null)map.getOverlays().remove(destMarker);destMarker=new Marker(map);destMarker.setPosition(gp(p));destMarker.setTitle(title);map.getOverlays().add(destMarker);follow=false;map.getController().animateTo(gp(p));map.getController().setZoom(14.0);map.invalidate();guide.setText("Крайна точка: "+title);}
 void find(){if(busy||navigating)return;String q=destination.getText().toString().trim();if(q.isEmpty())return;
  String[] parts=q.split("[,; ]+");if(parts.length==2){try{double lat=Double.parseDouble(parts[0]),lon=Double.parseDouble(parts[1]);if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180)throw new IllegalArgumentException();choose(new Geometry.Point(lat,lon),q);return;}catch(Exception ignored){}}
  if(SystemClock.elapsedRealtime()-lastSearch<1500&&lastSearch!=0)return;lastSearch=SystemClock.elapsedRealtime();busy=true;searching=true;status.setText("Търсене на адрес…");
  executor.submit(()->{try{List<Routing.Place> places=Routing.search(q);runOnUiThread(()->{busy=false;searching=false;if(isFinishing())return;if(places.isEmpty()){status.setText("Няма резултати.");return;}status.setText("Избери точния адрес.");String[] names=places.stream().map(Routing.Place::label).toArray(String[]::new);new AlertDialog.Builder(this).setTitle("Резултати").setItems(names,(d,i)->choose(places.get(i).point(),names[i])).show();});}catch(Exception e){runOnUiThread(()->{busy=false;searching=false;status.setText("Търсене: "+e.getMessage());});}});
 }
 void clearRoute(){route=null;navigating=false;generation++;if(line!=null){map.getOverlays().remove(line);line=null;}map.invalidate();}
 void calculate(boolean reroute){if(busy){status.setText("Заявката вече се обработва.");return;}if(target==null||!fresh()){status.setText("Необходима е крайна точка и точен GPS.");return;}if(lastRequest!=0&&SystemClock.elapsedRealtime()-lastRequest<20000){status.setText("Изчакай "+Math.max(1,(20000-SystemClock.elapsedRealtime()+lastRequest+999)/1000)+" s преди нова заявка.");return;}lastRequest=SystemClock.elapsedRealtime();busy=true;calculating=true;int token=++generation;Geometry.Point from=point(fix),to=target;Routing.Profile p=profile;if(!reroute)clearRoute();token=generation;final int requestToken=token;
  status.setText(reroute?"Отклонение: преизчисляване…":"Изчисляване на маршрут за камион…");guide.setText("Изчаква се маршрут — не следвай стара инструкция.");
  executor.submit(()->{try{Routing.Route r=Routing.fetch(from,to,p);runOnUiThread(()->{busy=false;calculating=false;if(requestToken!=generation||isFinishing())return;route=r;progress=0;seg=0;next=Math.min(1,r.steps().size()-1);off=0;announced=-1;if(line!=null)map.getOverlays().remove(line);line=new Polyline(map);List<GeoPoint> points=new ArrayList<>();for(Geometry.Point x:r.points())points.add(gp(x));line.setPoints(points);line.setColor(0xff168cff);line.setWidth(dp(6));map.getOverlays().add(1,line);map.invalidate();guide.setText("Маршрут за камион • "+r.steps().get(0).text());metrics.setText(String.format(Locale.US,"%.1f km • %d мин • %.1f t",r.km(),Math.round(r.seconds()/60),p.weight()));status.setText(r.restrictedWarning()?"Има ограничения по час — провери знаците.":"Маршрутът е тестов. Провери пътните знаци.");if(reroute||pendingStart){pendingStart=false;startNav();}else{follow=false;status.setText("Маршрутът е готов. Натисни Старт.");map.post(()->{if(navigating)return;try{map.zoomToBoundingBox(BoundingBox.fromGeoPoints(points),true,dp(35));}catch(Exception ignored){}});}});}catch(Exception e){runOnUiThread(()->{busy=false;calculating=false;if(requestToken!=generation)return;pendingStart=false;clearRoute();guide.setText("Няма маршрут за камион.");status.setText("Маршрут: "+e.getMessage()+" — без замяна с маршрут за кола.");});}});
 }
 void startNav(){
 if(!consent)return;
 if(searching){status.setText("Първо избери резултат от търсенето.");guide.setText("Очаква се крайна точка.");return;}
 if(target==null){status.setText("Избери крайна точка.");guide.setText("Няма избрана дестинация.");return;}
 if(calculating){pendingStart=true;status.setText("Автоматичен старт след изчисляване.");guide.setText("Изчислява се маршрут за камион…");return;}
 if(!fresh()){pendingStart=true;status.setText("Старт заявен • изчаква се точен GPS.");guide.setText("Няма актуална GPS позиция.");return;}
 if(route==null){pendingStart=true;calculate(false);return;}
 pendingStart=false;navigating=true;follow=true;status.setText("НАВИГАЦИЯ АКТИВНА • тестов режим");map.getController().setZoom(17.0);map.getController().setCenter(gp(point(fix)));tick();
 }
 void stopNav(){pendingStart=false;navigating=false;generation++;if(tts!=null)tts.stop();guide.setText("Навигацията е спряна.");status.setText("Може да избереш нов маршрут.");}
 void tick(){if(!fresh()||busy){guide.setText("GPS/маршрут не е потвърден — изчакай.");return;}Routing.Route r=route;Geometry.Point p=point(fix);Geometry.Match m=Geometry.match(p,r.points(),r.distances(),Math.max(0,seg-5),Math.min(r.points().size()-1,seg+200));
  double limit=Math.max(80,fix.getAccuracy()*2.5);
  if(m.distance()>limit){off++;status.setText("НАВИГАЦИЯ • отклонение "+Math.round(m.distance())+" m");guide.setText("Извън маршрута — провери пътя.");if(off>=4&&SystemClock.elapsedRealtime()-lastRequest>=20000){calculate(true);}return;}off=0;status.setText("НАВИГАЦИЯ АКТИВНА • "+(r.restrictedWarning()?"провери часовите ограничения":"тестов режим"));
  if(m.along()+60>=progress){progress=Math.max(progress,m.along());seg=m.segment();}
  double total=r.distances()[r.distances().length-1];double remaining=Math.max(0,total-progress);
  if(remaining<35&&Geometry.distance(p,r.points().get(r.points().size()-1))<40){guide.setText("Близо до крайната точка. Провери входа.");navigating=false;status.setText("КРАЙ НА МАРШРУТА");say("Близо до крайната точка.");return;}
  while(next<r.steps().size()-1&&r.distances()[r.steps().get(next).index()]<progress-15)next++;
  Routing.Step s=r.steps().get(next);double gap=Math.max(0,r.distances()[s.index()]-progress);
  guide.setText(String.format(Locale.US,"%s\nСлед %.0f m",s.text(),gap));metrics.setText(String.format(Locale.US,"Остават %.1f km • %.0f km/h • GPS ±%.0f m",remaining/1000,fix.getSpeed()*3.6,fix.getAccuracy()));
  double trigger=Math.max(100,Math.min(500,fix.getSpeed()*15));if(gap<=trigger&&announced!=next){announced=next;say(s.voice());}
 }
 void say(String s){if(voice&&tts!=null)tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"step-"+generation+"-"+next);}
 @Override protected void onResume(){super.onResume();if(map!=null)map.onResume();watchdog.removeCallbacks(gpsWatch);watchdog.post(gpsWatch);if(consent&&lm!=null&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGps();}
 @Override protected void onPause(){super.onPause();watchdog.removeCallbacks(gpsWatch);if(map!=null)map.onPause();if(lm!=null)lm.removeUpdates(this);fix=null;if(navigating||pendingStart||calculating)stopNav();}
 
 @Override protected void onDestroy(){super.onDestroy();if(lm!=null)lm.removeUpdates(this);if(tts!=null)tts.shutdown();executor.shutdownNow();if(map!=null)map.onDetach();}
}
