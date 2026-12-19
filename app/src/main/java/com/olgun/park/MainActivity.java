package com.olgun.park;
import android.app.*;import android.os.*;import android.content.*;import android.content.pm.PackageManager;import android.graphics.*;import android.graphics.drawable.GradientDrawable;import android.location.*;import android.hardware.*;import android.net.Uri;import android.provider.MediaStore;import android.view.*;import android.widget.*;import org.json.*;import java.io.*;import java.util.*;
public class MainActivity extends Activity implements SensorEventListener,LocationListener {
 SharedPreferences p; LocationManager lm; SensorManager sm; Location here; LinearLayout root; TextView status,detail,parkNote; ImageView photo; Button saveButton,photoButton,noteButton; LinearLayout attachmentRow; boolean photoDirty=true; MapView map; Handler h=new Handler(); float heading; boolean saving=false, visible=false, prompted=false, ending=false, settingsAsked=false, permissionAsked=false; final int blue=0xff0284c7, lightGray=0xffe5e7eb; Dialog photoDialog; 
 int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
 GradientDrawable bg(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(12));return d;}
 TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(17);return t;}
 void add(View v,int height){LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));a.setMargins(dp(14),dp(5),dp(14),dp(5));root.addView(v,a);}
 Button makeButton(String s,int c,Runnable f){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextColor(c==lightGray?0xff334155:-1);b.setBackground(bg(c));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(6),0,dp(6),0);b.setTextSize(14);b.setOnClickListener(v->f.run());return b;}
 void button(String s,int c,Runnable f){add(makeButton(s,c,f),48);}
 LinearLayout newRow(){LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);add(row,52);return row;}
 void pair(LinearLayout row,Button first,Button second){LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-1,1);left.setMarginEnd(dp(4));row.addView(first,left);LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-1,1);right.setMarginStart(dp(4));row.addView(second,right);}
 void vibrateShort(){try{Vibrator v=(Vibrator)getSystemService(VIBRATOR_SERVICE);if(v!=null&&v.hasVibrator())v.vibrate(VibrationEffect.createOneShot(65,VibrationEffect.DEFAULT_AMPLITUDE));}catch(Exception ignored){}}
 // Exactly two seconds; cancel if the finger lifts, moves or the scroll view intercepts.
 void holdTwoSeconds(View view,Runnable action){final int slop=ViewConfiguration.get(this).getScaledTouchSlop();view.setClickable(true);view.setOnTouchListener(new View.OnTouchListener(){float x,y;boolean active=false,triggered=false;final Runnable held=()->{if(active&&visible&&!ending&&view.isShown()){triggered=true;active=false;view.setPressed(false);vibrateShort();action.run();}};void cancel(){h.removeCallbacks(held);active=false;view.setPressed(false);}public boolean onTouch(View v,MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:x=e.getX();y=e.getY();active=true;triggered=false;v.setPressed(true);h.postDelayed(held,2000);return true;case MotionEvent.ACTION_MOVE:if(Math.abs(e.getX()-x)>slop||Math.abs(e.getY()-y)>slop)cancel();return true;case MotionEvent.ACTION_UP:boolean tap=active&&!triggered;cancel();if(tap)v.performClick();return true;case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_POINTER_DOWN:cancel();return true;default:return true;}}});}
 class SquarePhoto extends ImageView{SquarePhoto(){super(MainActivity.this);}@Override protected void onMeasure(int w,int ht){int side=MeasureSpec.getSize(w);super.onMeasure(MeasureSpec.makeMeasureSpec(side,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(side,MeasureSpec.EXACTLY));}}
 void bindPhotoGestures(){
  final int slop=ViewConfiguration.get(this).getScaledTouchSlop();
  final int doubleSlop=ViewConfiguration.get(this).getScaledDoubleTapSlop();
  photo.setOnTouchListener(new View.OnTouchListener(){float x,y,lastX,lastY;long lastUp=0;boolean active=false;
   final Runnable hold=()->{if(active&&visible&&!ending&&photo.isShown()){active=false;lastUp=0;photo.setPressed(false);vibrateShort();capturePhoto();}};
   void cancel(){h.removeCallbacks(hold);active=false;photo.setPressed(false);}
   public boolean onTouch(View v,MotionEvent e){switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:x=e.getX();y=e.getY();active=true;v.setPressed(true);h.postDelayed(hold,2000);return true;
    case MotionEvent.ACTION_MOVE:if(Math.abs(e.getX()-x)>slop||Math.abs(e.getY()-y)>slop){cancel();lastUp=0;}return true;
    case MotionEvent.ACTION_UP:boolean tapped=active;cancel();if(tapped){long now=e.getEventTime();if(lastUp!=0&&now-lastUp<=ViewConfiguration.getDoubleTapTimeout()&&Math.abs(e.getX()-lastX)<=doubleSlop&&Math.abs(e.getY()-lastY)<=doubleSlop){lastUp=0;v.performClick();}else{lastUp=now;lastX=e.getX();lastY=e.getY();}}return true;
    case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_POINTER_DOWN:cancel();lastUp=0;return true;
    default:return true;}
   }
  });
 }
 void showFullPhoto(){if(photoDialog!=null&&photoDialog.isShowing())return;Bitmap bitmap=BitmapFactory.decodeFile(new File(getFilesDir(),"park.jpg").getPath());if(bitmap==null){toast("Fotoğraf açılamadı");return;}
  Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);photoDialog=d;
  ImageView full=new ImageView(this);full.setBackgroundColor(0xff000000);full.setScaleType(ImageView.ScaleType.FIT_CENTER);full.setImageBitmap(bitmap);full.setContentDescription("Park fotoğrafı, tam ekran. Geri tuşu veya çift dokunma ile kapatın.");full.setClickable(true);
  GestureDetector gestures=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){@Override public boolean onDown(MotionEvent e){return true;}@Override public boolean onDoubleTap(MotionEvent e){d.dismiss();return true;}});
  full.setOnTouchListener((v,e)->gestures.onTouchEvent(e));full.setOnClickListener(v->d.dismiss());
  d.setContentView(full,new ViewGroup.LayoutParams(-1,-1));d.setCancelable(true);d.setOnDismissListener(v->{if(photoDialog==d)photoDialog=null;});d.show();
  Window w=d.getWindow();if(w!=null){w.setLayout(-1,-1);w.setBackgroundDrawableResource(android.R.color.black);if(Build.VERSION.SDK_INT>=30){w.setDecorFitsSystemWindows(false);WindowInsetsController c=w.getInsetsController();if(c!=null){c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);c.hide(WindowInsets.Type.systemBars());}}else{w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);}}
 }
 void requestParkSave(){if(saving){toast("GPS konumu bekleniyor");return;}saving=true;startLocation();if(TrackingService.latest!=null)here=TrackingService.latest;if(freshLocation())save();else{refresh();toast("GPS konumu bekleniyor");}}
 boolean freshLocation(){return here!=null&&here.hasAccuracy()&&here.getAccuracy()<=100&&System.currentTimeMillis()-here.getTime()>=0&&System.currentTimeMillis()-here.getTime()<30000;}
 void capturePhoto(){if(!has())return;try{startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE),7);}catch(Exception e){toast("Kamera bulunamadı");}}
 // Render a single branded image. Only the clickable map URL is sent as caption.
 File createShareCard(String note) throws IOException {
  final int width=960, pad=32, headerHeight=100;
  android.text.TextPaint textPaint=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
  textPaint.setColor(0xff000000);textPaint.setTextSize(34);textPaint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
  String noteText="Park Notu: "+(note.isEmpty()?"Eklenmedi":note);
  android.text.SpannableString styled=new android.text.SpannableString(noteText);
  styled.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),0,"Park Notu:".length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  android.text.StaticLayout noteLayout=android.text.StaticLayout.Builder.obtain(styled,0,styled.length(),textPaint,width-2*pad)
     .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL).setIncludePad(true).setLineSpacing(6,1).build();
  if(noteLayout.getHeight()>5000)throw new IOException("Park notu çok uzun");
  Bitmap image=null;
  File source=new File(getFilesDir(),"park.jpg");
  if(source.isFile()&&source.length()>0){
   BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(source.getPath(),bounds);
   BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=1;
   while(Math.max(bounds.outWidth,bounds.outHeight)/opt.inSampleSize>1920)opt.inSampleSize*=2;
   image=BitmapFactory.decodeFile(source.getPath(),opt);
   if(image==null)throw new IOException("Fotoğraf açılamadı");
  }
  int noteTop=pad+headerHeight+24;
  int photoTop=noteTop+noteLayout.getHeight()+24;
  int photoHeight=image==null?0:Math.max(1,Math.min(1200,Math.round((width-2*pad)*(float)image.getHeight()/image.getWidth())));
  int height=photoTop+photoHeight+pad;
  Bitmap result=null;File temp=null;
  try{
   result=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
   Canvas canvas=new Canvas(result);canvas.drawColor(0xfff8fafc);
   Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
   brush.setColor(0xff111827);canvas.drawRoundRect(new RectF(pad,pad,width-pad,pad+headerHeight),20,20,brush);
   brush.setColor(Color.WHITE);brush.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));brush.setTextSize(46);brush.setTextAlign(Paint.Align.CENTER);
   float centerY=pad+headerHeight/2f-(brush.ascent()+brush.descent())/2f;canvas.drawText("Araç Park Yeri",width/2f,centerY,brush);
   canvas.save();canvas.translate(pad,noteTop);noteLayout.draw(canvas);canvas.restore();
   if(image!=null){
    float scale=Math.min((width-2f*pad)/image.getWidth(),photoHeight/(float)image.getHeight());
    float dw=image.getWidth()*scale,dh=image.getHeight()*scale;
    RectF dst=new RectF((width-dw)/2f,photoTop+(photoHeight-dh)/2f,(width+dw)/2f,photoTop+(photoHeight+dh)/2f);
    canvas.drawBitmap(image,null,dst,brush);
   }
   temp=File.createTempFile("park-card-",".jpg",getCacheDir());
   try(FileOutputStream out=new FileOutputStream(temp)){if(!result.compress(Bitmap.CompressFormat.JPEG,94,out))throw new IOException("JPEG");}
   return temp;
  }catch(IOException|RuntimeException e){if(temp!=null)temp.delete();throw new IOException("Paylaşım görseli oluşturulamadı",e);}
  finally{if(image!=null)image.recycle();if(result!=null)result.recycle();}
 }
 void sharePark(){
  if(!has())return;
  String link="https://www.google.com/maps/search/?api=1&query="+Uri.encode(lat()+","+lon());
  String note=p.getString("note","").trim();
  Intent send=new Intent(Intent.ACTION_SEND);send.setType("image/jpeg");send.putExtra(Intent.EXTRA_TEXT,link);
  File card=null;
  try{
   card=createShareCard(note);
   Uri image=ParkShareProvider.snapshot(this,card);
   send.putExtra(Intent.EXTRA_STREAM,image);
   send.setClipData(ClipData.newRawUri("Araç Park Yeri",image));
   send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  }catch(IOException e){toast("Paylaşım görseli hazırlanamadı. Tekrar deneyin.");return;}
  finally{if(card!=null)card.delete();}
  for(String target:new String[]{"com.whatsapp","com.whatsapp.w4b"}){
   try{startActivity(new Intent(send).setPackage(target));return;}catch(ActivityNotFoundException|SecurityException ignored){}
  }
  toast("WhatsApp bulunamadı. Başka bir uygulama seçebilirsiniz.");
  try{startActivity(Intent.createChooser(send,"Park yerini paylaş"));}catch(ActivityNotFoundException e){toast("Paylaşım uygulaması bulunamadı");}
 }
 void findCar(){if(!has())return;prompted=false;p.edit().putBoolean("finding",true).apply();String s=lat()+","+lon();try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:"+s+"?q="+s+"(Araç)")));}catch(Exception e){toast("Harita uygulaması bulunamadı");}}
 public void onCreate(Bundle b){super.onCreate(b);p=getSharedPreferences("park",0);lm=(LocationManager)getSystemService(LOCATION_SERVICE);sm=(SensorManager)getSystemService(SENSOR_SERVICE);getWindow().setStatusBarColor(0xfff8fafc);getWindow().setNavigationBarColor(0xfff8fafc);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);ScrollView sc=new ScrollView(this);sc.setBackgroundColor(0xfff8fafc);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(0,dp(12),0,dp(12));root.setBackgroundColor(0xfff8fafc);sc.addView(root);setContentView(sc);if(Build.VERSION.SDK_INT>=30){sc.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return WindowInsets.CONSUMED;});sc.requestApplyInsets();}TextView title=label("Araç Park Yeri",23,-1);title.setTypeface(null,1);title.setBackground(bg(0xff111827));add(title,56);add(label("Aracınızın Park Konumu",19,0xff334155),38);map=new MapView();add(map,180);status=label("",21,blue);add(status,64);detail=label("",14,0xff475569);add(detail,-2);LinearLayout locationRow=newRow();saveButton=makeButton("Park Yerini Kaydet",0xffea580c,()->{if(p.contains("time"))toast("Yeniden kaydetmek için 2 saniye basılı tutun");else requestParkSave();});Button findButton=makeButton("Aracımı Bul",blue,()->findCar());Button shareButton=makeButton("Paylaş",0xff15803d,()->sharePark());shareButton.setTypeface(null,Typeface.BOLD);saveButton.setTextSize(13);findButton.setTextSize(13);shareButton.setTextSize(13);LinearLayout.LayoutParams l1=new LinearLayout.LayoutParams(0,-1,1.2f);l1.setMarginEnd(dp(4));locationRow.addView(saveButton,l1);LinearLayout.LayoutParams l2=new LinearLayout.LayoutParams(0,-1,1f);l2.setMargins(dp(4),0,dp(4),0);locationRow.addView(findButton,l2);LinearLayout.LayoutParams l3=new LinearLayout.LayoutParams(0,-1,.8f);l3.setMarginStart(dp(4));locationRow.addView(shareButton,l3);holdTwoSeconds(saveButton,()->requestParkSave());attachmentRow=newRow();photoButton=makeButton("Fotoğraf",lightGray,()->capturePhoto());noteButton=makeButton("Park Notu",lightGray,()->editNote());pair(attachmentRow,photoButton,noteButton);photo=new SquarePhoto();photo.setContentDescription("Park fotoğrafı. Çift dokunarak büyütün, 2 saniye basılı tutarak değiştirin.");photo.setScaleType(ImageView.ScaleType.CENTER_CROP);photo.setBackgroundColor(0xffe5e7eb);photo.setVisibility(View.GONE);photo.setOnClickListener(v->showFullPhoto());bindPhotoGestures();LinearLayout.LayoutParams square=new LinearLayout.LayoutParams(-1,-2);square.setMargins(0,dp(5),0,dp(5));root.addView(photo,square);parkNote=label("",15,0xff000000);parkNote.setTypeface(null,Typeface.BOLD);parkNote.setPadding(dp(10),dp(8),dp(10),dp(8));parkNote.setBackground(bg(0xffffffff));parkNote.setVisibility(View.GONE);parkNote.setOnClickListener(v->toast("Notu değiştirmek için 2 saniye basılı tutun"));holdTwoSeconds(parkNote,()->editNote());add(parkNote,-2);button("Kaydı Sil",0xffdc2626,()->confirmDelete(1));add(label("Muhammed Yusuf OLGUN",12,0xffcbd5e1),30);p.edit().remove("history").apply();cancelAlarm();refresh();h.post(tick);}
 Runnable tick=new Runnable(){public void run(){if(TrackingService.latest!=null){here=TrackingService.latest;if(saving&&freshLocation())save();}refresh();checkArrival();h.postDelayed(this,1000);}};
 boolean has(){if(p.contains("time"))return true;toast("Önce park yerini kaydedin");return false;} double lat(){return Double.parseDouble(p.getString("lat","0"));}double lon(){return Double.parseDouble(p.getString("lon","0"));}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void startLocation(){if(ending)return;if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED&&checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){if(!permissionAsked){permissionAsked=true;requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},1);}return;}if(!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)&&!settingsAsked){settingsAsked=true;new AlertDialog.Builder(this).setTitle("GPS kapalı").setMessage("Konum ayarlarını açmak ister misiniz?").setPositiveButton("Aç",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))).setNegativeButton("İptal",null).show();}if(!TrackingService.running)startForegroundService(new Intent(this,TrackingService.class));if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!getPreferences(0).getBoolean("notificationAsked",false)){getPreferences(0).edit().putBoolean("notificationAsked",true).apply();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},3);}}
 public void onRequestPermissionsResult(int r,String[] a,int[] g){super.onRequestPermissionsResult(r,a,g);if(r==1&&g.length>0)startLocation();}
 void checkArrival(){if(!visible||prompted||ending||(photoDialog!=null&&photoDialog.isShowing())||!p.getBoolean("finding",false)||!p.contains("time")||here==null||here.getAccuracy()>30||System.currentTimeMillis()-here.getTime()>15000)return;float[] d=new float[1];Location.distanceBetween(here.getLatitude(),here.getLongitude(),lat(),lon(),d);if(d[0]<=25){prompted=true;askStop(true);}}
 void askStop(boolean near){new AlertDialog.Builder(this).setTitle(near?"Araca yaklaştınız":"Uygulamayı sonlandır").setMessage("Konum takibi durdurulsun ve uygulama tamamen kapatılsın mı?").setPositiveButton("Evet",(d,w)->{ending=true;saving=false;visible=false;p.edit().putBoolean("finding",false).apply();cancelAlarm();h.removeCallbacksAndMessages(null);sm.unregisterListener(this);stopService(new Intent(this,TrackingService.class));here=null;finishAndRemoveTask();}).setNegativeButton("Hayır",null).show();}
 public void onLocationChanged(Location l){if(here==null||l.getAccuracy()<=here.getAccuracy()+15||l.getTime()-here.getTime()>15000)here=l;if(saving&&freshLocation())save();refresh();}
 public void onProviderEnabled(String s){} public void onProviderDisabled(String s){} public void onStatusChanged(String s,int i,Bundle b){}
 void save(){if(!freshLocation())return;saving=false;prompted=false;p.edit().putBoolean("finding",false).apply();cancelAlarm();new File(getFilesDir(),"park.jpg").delete();long now=System.currentTimeMillis();p.edit().putString("lat",""+here.getLatitude()).putString("lon",""+here.getLongitude()).putLong("time",now).putString("note","").remove("history").apply();refresh();toast("Park yeri kaydedildi");}
 void editNote(){if(!has())return;EditText e=new EditText(this);e.setHint("Kat, blok, park numarası");e.setText(p.getString("note",""));new AlertDialog.Builder(this).setTitle("Park Notu").setView(e).setPositiveButton("Kaydet",(d,w)->{p.edit().putString("note",e.getText().toString()).apply();refresh();}).setNegativeButton("İptal",null).show();}
 void refresh(){if(!p.contains("time")){status.setText("Park konumu kaydedilmedi");detail.setText("");}else{long sec=(System.currentTimeMillis()-p.getLong("time",0))/1000;float[] a=new float[2];if(here!=null)Location.distanceBetween(here.getLatitude(),here.getLongitude(),lat(),lon(),a);status.setText((here==null?"GPS bekleniyor":Math.round(a[0])+" m")+"   |   "+String.format(Locale.US,"%02d:%02d:%02d",sec/3600,sec/60%60,sec%60));detail.setText(String.format(Locale.US,"%.6f, %.6f",lat(),lon()));}String note=p.getString("note","");boolean hasNote=p.contains("time")&&!note.trim().isEmpty();if(!note.contentEquals(parkNote.getText()))parkNote.setText(note);parkNote.setVisibility(hasNote?View.VISIBLE:View.GONE);File f=new File(getFilesDir(),"park.jpg");if(!p.contains("time")||!f.exists()){photo.setImageDrawable(null);photo.setVisibility(View.GONE);photoDirty=true;}else if(photoDirty){Bitmap image=BitmapFactory.decodeFile(f.getPath());photo.setImageBitmap(image);photo.setVisibility(image==null?View.GONE:View.VISIBLE);photoDirty=false;}boolean hasPhoto=photo.getVisibility()==View.VISIBLE;photoButton.setVisibility(hasPhoto?View.GONE:View.VISIBLE);noteButton.setVisibility(hasNote?View.GONE:View.VISIBLE);attachmentRow.setVisibility(hasPhoto&&hasNote?View.GONE:View.VISIBLE);String saveText=saving?"GPS bekleniyor":p.contains("time")?"Park Yeri Kaydedildi":"Park Yerini Kaydet";if(!saveText.contentEquals(saveButton.getText())){saveButton.setText(saveText);boolean saved=!saving&&p.contains("time");saveButton.setBackground(bg(saved?0xfffacc15:0xffea580c));saveButton.setTextColor(saved?0xff1f2937:0xffffffff);}map.invalidate();}
 void confirmDelete(int step){if(!has())return;new AlertDialog.Builder(this).setTitle("Kaydı Sil — "+step+"/3").setMessage(step==3?"Son onay: park kaydı kalıcı olarak silinsin mi?":"Park kaydını silmek istediğinizden emin misiniz?").setPositiveButton(step==3?"Sil":"Evet",(d,w)->{if(step<3){confirmDelete(step+1);return;}saving=false;prompted=false;p.edit().putBoolean("finding",false).remove("time").remove("note").remove("lat").remove("lon").remove("history").apply();new File(getFilesDir(),"park.jpg").delete();cancelAlarm();refresh();}).setNegativeButton("İptal",null).show();}
 void history(){new AlertDialog.Builder(this).setTitle("Park Geçmişi").setMessage(p.getString("history","Kayıt yok")).setPositiveButton("Kapat",null).show();}
 PendingIntent alarm(){return PendingIntent.getBroadcast(this,8,new Intent(this,Reminder.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 void cancelAlarm(){((AlarmManager)getSystemService(ALARM_SERVICE)).cancel(alarm());}
 void remind(){if(!has())return;if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},2);return;}EditText e=new EditText(this);e.setInputType(2);e.setHint("Dakika");new AlertDialog.Builder(this).setTitle("Park hatırlatması").setView(e).setPositiveButton("Kur",(d,w)->{try{long m=Long.parseLong(e.getText().toString());if(m<=0||m>10080)throw new Exception();((AlarmManager)getSystemService(ALARM_SERVICE)).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,SystemClock.elapsedRealtime()+m*60000,alarm());toast("Hatırlatma kuruldu");}catch(Exception x){toast("Geçerli dakika girin");}}).setNegativeButton("İptal",null).show();}
 protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r!=7||c!=RESULT_OK)return;if(!p.contains("time")){toast("Önce park yerini kaydedin");return;}Object data=d==null||d.getExtras()==null?null:d.getExtras().get("data");if(!(data instanceof Bitmap)){toast("Kamera fotoğraf döndürmedi");return;}android.util.AtomicFile file=new android.util.AtomicFile(new File(getFilesDir(),"park.jpg"));FileOutputStream out=null;try{out=file.startWrite();if(!((Bitmap)data).compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException("JPEG");file.finishWrite(out);photoDirty=true;refresh();}catch(Exception e){if(out!=null)file.failWrite(out);toast("Fotoğraf kaydedilemedi");}}
 protected void onResume(){super.onResume();visible=true;startLocation();Sensor s=sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);if(s!=null)sm.registerListener(this,s,SensorManager.SENSOR_DELAY_UI);photoDirty=true;refresh();}
 protected void onPause(){super.onPause();visible=false;sm.unregisterListener(this);}protected void onDestroy(){h.removeCallbacksAndMessages(null);if(photoDialog!=null)photoDialog.dismiss();super.onDestroy();}
 public void onSensorChanged(SensorEvent e){float[] r=new float[9],o=new float[3];SensorManager.getRotationMatrixFromVector(r,e.values);SensorManager.getOrientation(r,o);heading=(float)Math.toDegrees(o[0]);map.invalidate();}public void onAccuracyChanged(Sensor s,int a){}
 class MapView extends View{Paint q=new Paint(3);MapView(){super(MainActivity.this);}protected void onDraw(Canvas c){float w=getWidth(),hh=getHeight();c.drawColor(0xffe7ece7);q.setColor(-1);q.setStrokeWidth(dp(9));for(int i=1;i<6;i++){c.drawLine(w*i/6,0,w*i/6-dp(25),hh,q);}for(int i=1;i<4;i++)c.drawLine(0,hh*i/4,w,hh*i/4-dp(12),q);q.setColor(blue);c.drawCircle(w/2,hh/2,dp(23),q);q.setColor(-1);q.setTextSize(dp(25));q.setTextAlign(Paint.Align.CENTER);c.drawText("P",w/2,hh/2+dp(9),q);if(here!=null&&p.contains("time")){Location target=new Location("park");target.setLatitude(lat());target.setLongitude(lon());c.save();c.rotate(here.bearingTo(target)-heading,w/2,hh/2);q.setColor(blue);Path a=new Path();a.moveTo(w/2,dp(8));a.lineTo(w/2-dp(10),dp(30));a.lineTo(w/2+dp(10),dp(30));a.close();c.drawPath(a,q);c.restore();}q.setColor(0xff475569);q.setTextSize(dp(11));c.drawText("Şematik görünüm • GPS yönü",w/2,hh-dp(8),q);}}
}