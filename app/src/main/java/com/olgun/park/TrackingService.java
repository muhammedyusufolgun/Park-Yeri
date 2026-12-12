package com.olgun.park;
import android.app.*;import android.content.*;import android.location.*;import android.os.*;
public class TrackingService extends Service implements LocationListener {
 public static volatile Location latest; public static volatile boolean running;
 LocationManager manager; boolean arrived;
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){
 if(i!=null&&"STOP".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
 NotificationManager n=getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel("tracking","Konum takibi",NotificationManager.IMPORTANCE_LOW));NotificationChannel arrival=new NotificationChannel("arrival_silent","Araca yaklaşıldı",NotificationManager.IMPORTANCE_HIGH);arrival.setSound(null,null);arrival.enableVibration(false);n.createNotificationChannel(arrival);
 startForeground(20,notification(false));running=true;
 if(manager==null){manager=getSystemService(LocationManager.class);try{manager.requestLocationUpdates(LocationManager.GPS_PROVIDER,2000,1,this);}catch(Exception e){}try{manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,3000,1,this);}catch(Exception e){}}
 return START_NOT_STICKY;}
 Notification notification(boolean near){Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);PendingIntent open=PendingIntent.getActivity(this,20,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);return new Notification.Builder(this,near?"arrival_silent":"tracking").setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("Araç Park Yeri").setContentText(near?"Araca yaklaştınız. Sonlandırmak için açın.":"Konum takibi aktif").setContentIntent(open).setOngoing(!near).setAutoCancel(near).build();}
 public void onLocationChanged(Location l){if(latest==null||l.getAccuracy()<=latest.getAccuracy()+15||l.getTime()-latest.getTime()>15000)latest=l;android.content.SharedPreferences p=getSharedPreferences("park",0);if(!p.getBoolean("finding",false)){arrived=false;return;}float[] d=new float[1];Location.distanceBetween(latest.getLatitude(),latest.getLongitude(),Double.parseDouble(p.getString("lat","0")),Double.parseDouble(p.getString("lon","0")),d);if(!arrived&&latest.getAccuracy()<=30&&d[0]<=25){arrived=true;signalArrival();getSystemService(NotificationManager.class).notify(21,notification(true));}}
 void signalArrival(){try{Vibrator v=(Vibrator)getSystemService(VIBRATOR_SERVICE);if(v!=null&&v.hasVibrator())v.vibrate(VibrationEffect.createOneShot(180,VibrationEffect.DEFAULT_AMPLITUDE));}catch(Exception e){}try{android.media.ToneGenerator t=new android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION,85);Handler h=new Handler(Looper.getMainLooper());for(int j=0;j<3;j++)h.postDelayed(()->t.startTone(android.media.ToneGenerator.TONE_PROP_BEEP,150),j*300L);h.postDelayed(t::release,1000);}catch(Exception e){}}
 public void onProviderEnabled(String s){}public void onProviderDisabled(String s){}public void onStatusChanged(String s,int a,Bundle b){}
 public void onDestroy(){if(manager!=null)manager.removeUpdates(this);latest=null;running=false;getSystemService(NotificationManager.class).cancel(21);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}