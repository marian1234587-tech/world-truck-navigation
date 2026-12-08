package bg.worldtruck.navigation;
import org.json.*;
import java.util.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class Routing {
 static final String AGENT="WorldTruckNavigation-PersonalAlpha/0.1 (+https://github.com/marian1234587-tech/world-truck-navigation)";
 record Profile(double height,double width,double length,double weight,double axleLoad,int axles,boolean hazmat) {
  Profile {if(!valid(height,1,6)||!valid(width,1,4)||!valid(length,2,35)||!valid(weight,1,100)||!valid(axleLoad,1,25)||axles<2||axles>12||axleLoad>weight)throw new IllegalArgumentException("Провери габаритите и теглото");}
  private static boolean valid(double n,double lo,double hi){return Double.isFinite(n)&&n>=lo&&n<=hi;}
 }
 record Step(int index,String text,String voice) {}
 record Route(List<Geometry.Point> points,double[] distances,List<Step> steps,double km,double seconds,boolean restrictedWarning) {}
 record Place(String label, Geometry.Point point) {}
 static JSONObject point(Geometry.Point p) throws JSONException {
  return new JSONObject().put("lat",p.lat()).put("lon",p.lon()).put("search_filter",new JSONObject().put("exclude_restricted",true));
 }
 static JSONObject request(Geometry.Point a,Geometry.Point b,Profile p) throws JSONException {
  JSONObject truck=new JSONObject().put("height",p.height()).put("width",p.width()).put("length",p.length()).put("weight",p.weight()).put("axle_load",p.axleLoad()).put("axle_count",p.axles()).put("hazmat",p.hazmat()).put("top_speed",90).put("hgv_no_access_penalty",43200);
  return new JSONObject().put("locations",new JSONArray().put(point(a)).put(point(b))).put("costing","truck").put("costing_options",new JSONObject().put("truck",truck)).put("units","kilometers").put("language","bg-BG").put("date_time",new JSONObject().put("type",0)).put("shape_format","polyline6");
 }
 static Route fetch(Geometry.Point a,Geometry.Point b,Profile p) throws Exception {
  JSONObject response=new JSONObject(get("https://valhalla1.openstreetmap.de/route?json="+URLEncoder.encode(request(a,b,p).toString(),"UTF-8")));
  JSONObject trip=response.getJSONObject("trip");if(trip.optInt("status",0)!=0)throw new IOException("Няма потвърден маршрут");
  JSONArray legs=trip.getJSONArray("legs");if(legs.length()!=1)throw new IOException("Неочакван маршрут");
  JSONObject leg=legs.getJSONObject(0), summary=trip.getJSONObject("summary");
  List<Geometry.Point> pts=Geometry.decode(leg.getString("shape"));List<Step> steps=new ArrayList<>();
  JSONArray arr=leg.getJSONArray("maneuvers");int previous=-1;
  for(int i=0;i<arr.length();i++){JSONObject m=arr.getJSONObject(i);int index=m.getInt("begin_shape_index");if(index<previous||index>=pts.size()||index<0)throw new IOException("Невалидни инструкции");previous=index;String text=m.getString("instruction");steps.add(new Step(index,text,m.optString("verbal_pre_transition_instruction",text)));}
  if(steps.isEmpty())throw new IOException("Няма инструкции");
  return new Route(pts,Geometry.cumulative(pts),steps,summary.getDouble("length"),summary.getDouble("time"),summary.optBoolean("has_time_restrictions",false));
 }
 static List<Place> search(String q) throws Exception {
  JSONArray a=new JSONArray(get("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=5&q="+URLEncoder.encode(q,"UTF-8")));
  List<Place> places=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);places.add(new Place(o.getString("display_name"),new Geometry.Point(o.getDouble("lat"),o.getDouble("lon"))));}return places;
 }
 static String get(String url)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setRequestProperty("User-Agent",AGENT);c.setRequestProperty("Accept","application/json");c.setConnectTimeout(15000);c.setReadTimeout(35000);
  try{int status=c.getResponseCode();if(status!=200){String detail="";try(InputStream err=c.getErrorStream()){if(err!=null){ByteArrayOutputStream e=new ByteArrayOutputStream();byte[] buf=new byte[512];int n;while(e.size()<4096&&(n=err.read(buf))!=-1)e.write(buf,0,n);JSONObject json=new JSONObject(e.toString("UTF-8"));detail=json.optString("error","");if(detail.length()>180)detail=detail.substring(0,180);}}catch(Exception ignored){}throw new IOException("HTTP "+status+(detail.isEmpty()?" — услугата отказа заявката":" — "+detail));}try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>16*1024*1024)throw new IOException("Прекалено голям отговор");out.write(b,0,n);}return out.toString(StandardCharsets.UTF_8.name());}}finally{c.disconnect();}
 }
}
