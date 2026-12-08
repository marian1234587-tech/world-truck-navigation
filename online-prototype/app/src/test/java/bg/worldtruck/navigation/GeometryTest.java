package bg.worldtruck.navigation;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class GeometryTest {
 @Test public void decodesZero(){var p=Geometry.decode("??_c\u007e@?");assertEquals(2,p.size());assertEquals(0,p.get(0).lat(),0);}
 @Test public void projection(){var p=List.of(new Geometry.Point(0,0),new Geometry.Point(0,.01));var d=Geometry.cumulative(p);var m=Geometry.match(new Geometry.Point(.001,.005),p,d,0,1);assertEquals(111,m.distance(),2);assertEquals(d[1]/2,m.along(),2);}
 @Test(expected=IllegalArgumentException.class) public void rejectsTruncated(){Geometry.decode("~");}
 @Test(expected=IllegalArgumentException.class) public void invalidTruck(){new Routing.Profile(4,2.55,16.5,40,11.5,1,false);}
 @Test public void accepts44T(){assertEquals(44,new Routing.Profile(4,2.55,16.5,44,11.5,5,false).weight(),0);}
}
