package bg.worldtruck.navigation;
import java.util.ArrayList;
import java.util.List;
final class Geometry {
 record Point(double lat,double lon) {}
 record Match(double distance,double along,int segment) {}
 static List<Point> decode(String shape) {
  List<Point> out=new ArrayList<>(); int[] i={0}; long lat=0,lon=0;
  while(i[0]<shape.length()) {lat+=read(shape,i);lon+=read(shape,i); Point p=new Point(lat/1e6,lon/1e6);
   if(Math.abs(p.lat())>90||Math.abs(p.lon())>180) throw new IllegalArgumentException("Invalid coordinates");out.add(p);}
  if(out.size()<2) throw new IllegalArgumentException("Empty route");return out;
 }
 private static long read(String s,int[] i) {
  long n=0;int shift=0,c;
  do {if(i[0]>=s.length()||shift>30)throw new IllegalArgumentException("Invalid shape"); c=s.charAt(i[0]++)-63;if(c<0||c>63)throw new IllegalArgumentException("Invalid shape");n|=(long)(c&31)<<shift;shift+=5;}while(c>=32);
  return (n&1)!=0?~(n>>1):n>>1;
 }
 static double distance(Point a,Point b) {
  double x=Math.toRadians(b.lat()-a.lat()), y=Math.toRadians(b.lon()-a.lon());
  double h=Math.pow(Math.sin(x/2),2)+Math.cos(Math.toRadians(a.lat()))*Math.cos(Math.toRadians(b.lat()))*Math.pow(Math.sin(y/2),2);
  return 12742000*Math.asin(Math.sqrt(Math.max(0,Math.min(1,h))));
 }
 static double[] cumulative(List<Point> pts) {
  double[] d=new double[pts.size()];for(int i=1;i<d.length;i++)d[i]=d[i-1]+distance(pts.get(i-1),pts.get(i));return d;
 }
 static Match match(Point p,List<Point> pts,double[] d,int start,int end) {
  double best=Double.POSITIVE_INFINITY,along=0;int seg=0;
  double lonScale=111195*Math.cos(Math.toRadians(p.lat()));
  for(int i=Math.max(0,start);i<Math.min(end,pts.size()-1);i++){
   Point a=pts.get(i),b=pts.get(i+1); double ax=(a.lon()-p.lon())*lonScale,ay=(a.lat()-p.lat())*111195,bx=(b.lon()-p.lon())*lonScale,by=(b.lat()-p.lat())*111195;
   double dx=bx-ax,dy=by-ay,den=dx*dx+dy*dy,t=den==0?0:Math.max(0,Math.min(1,-(ax*dx+ay*dy)/den));
   double dist=Math.hypot(ax+t*dx,ay+t*dy);if(dist<best){best=dist;seg=i;along=d[i]+t*(d[i+1]-d[i]);}
  }return new Match(best,along,seg);
 }
}
