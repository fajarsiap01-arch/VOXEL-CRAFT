package com.example.voxel;
import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.graphics.*;
import android.content.SharedPreferences;
import java.util.Random;

public class MainActivity extends Activity {
    Game game; android.opengl.GLSurfaceView gl;
    public void onCreate(Bundle b){super.onCreate(b); getWindow().addFlags(1024|128); game=new Game(); gl=new android.opengl.GLSurfaceView(this); gl.setEGLContextClientVersion(2); gl.setRenderer(new WorldRenderer(game)); game.setQuality(0); android.widget.FrameLayout frame=new android.widget.FrameLayout(this); frame.addView(gl); game.setBackgroundColor(0); frame.addView(game); setContentView(frame);}
    protected void onPause(){game.save(); gl.onPause(); super.onPause();} protected void onResume(){super.onResume(); if(gl!=null)gl.onResume();}
    class Game extends View {
        final int W=48,H=32,D=48,RW=160,RH=90;
        byte[] world=new byte[W*H*D]; 
        Paint p=new Paint(); Canvas c; float x=24.5f,y=20,z=24.5f,yaw=0,pitch=0,vy=0; boolean ground=false;
        volatile int revision=0; volatile float rx,ry,rz,ra,rp,rt; volatile boolean rr=true,re=true; int selected=1,moveId=-1,lookId=-1; boolean survival=false; int[] inventory=new int[13]; float mx,my,lastX,lastY; long lastTime; boolean dirty=false; boolean rain=false, effects=false; int quality=0; float clock=0;
        int[] colors={0,0x699e40,0x865d3d,0x85858a,0xb89b64,0x75502f,0x448b42,0x368eb5,0x888d92,0xc2914f,0x384a55,0xadc6ce,0xad673d};
        Game(){super(MainActivity.this); generate(); SharedPreferences s=getSharedPreferences("world",0); String data=s.getString("blocks",null); if(data!=null)try{byte[] a=android.util.Base64.decode(data,0); if(a.length==world.length)world=a;}catch(Exception ignored){} x=s.getFloat("x",x);y=s.getFloat("y",y);z=s.getFloat("z",z);yaw=s.getFloat("yaw",yaw);pitch=s.getFloat("pitch",pitch);survival=s.getBoolean("survival",false);for(int i=1;i<=12;i++)inventory[i]=s.getInt("item"+i,0);p.setAntiAlias(false);}
        void setQuality(int q){quality=q;effects=q>=2;android.util.DisplayMetrics dm=getResources().getDisplayMetrics();int w=Math.max(dm.widthPixels,dm.heightPixels),h=Math.min(dm.widthPixels,dm.heightPixels);int target=q==0?320:q==1?640:q==2?960:1440;int rw=Math.min(w,target);int rh=Math.max(1,Math.round((float)rw*h/w));gl.getHolder().setFixedSize(rw,rh);}
        int idx(int a,int b,int d){return (b*D+d)*W+a;}
        int block(int a,int b,int d){return a<0||a>=W||b<0||b>=H||d<0||d>=D?0:world[idx(a,b,d)];}
        void put(int a,int b,int d,int v){if(a>=0&&a<W&&b>=0&&b<H&&d>=0&&d<D){world[idx(a,b,d)]=(byte)v;dirty=true;revision++;}}
        void generate(){Random r=new Random(42); for(int a=0;a<W;a++)for(int d=0;d<D;d++){int h=10+(int)(2*Math.sin(a*.25)+2*Math.cos(d*.23)); for(int b=0;b<=h;b++)put(a,b,d,b==h?1:b>h-3?2:3);}
          for(int a=3;a<W-3;a++)for(int d=3;d<D-3;d++)if(r.nextFloat()<.012){int h=10+(int)(2*Math.sin(a*.25)+2*Math.cos(d*.23));for(int b=1;b<=4;b++)put(a,h+b,d,5);for(int u=-2;u<=2;u++)for(int v=-2;v<=2;v++)for(int b=3;b<=5;b++)if(Math.abs(u)+Math.abs(v)<4&&block(a+u,h+b,d+v)==0)put(a+u,h+b,d+v,6);} for(int a=0;a<W;a++)for(int d=0;d<D;d++){int h=10+(int)(2*Math.sin(a*.25)+2*Math.cos(d*.23));for(int b=h+1;b<=10;b++)if(block(a,b,d)==0)put(a,b,d,7);} for(int a=1;a<W-1;a++)for(int d=1;d<D-1;d++)for(int b=2;b<8;b++){if(block(a,b,d)==3&&r.nextFloat()<.045f)put(a,b,d,r.nextFloat()<.35f?11:8);}
          dirty=false;}
        void save(){SharedPreferences.Editor e=getSharedPreferences("world",0).edit().putString("blocks",android.util.Base64.encodeToString(world,0)).putBoolean("survival",survival).putFloat("x",x).putFloat("y",y).putFloat("z",z).putFloat("yaw",yaw).putFloat("pitch",pitch);for(int i=1;i<=12;i++)e.putInt("item"+i,inventory[i]);e.apply();dirty=false;}
        void craftMenu(){String[] names={"Rumput","Tanah","Batu","Pasir","Kayu","Daun","Air","Bijih","Bata","Batu gelap","Kristal","Papan"};String[] items=new String[15];for(int i=1;i<=12;i++)items[i-1]=names[i-1]+" x"+inventory[i];items[12]="1 kayu → 4 papan";items[13]="4 batu → 4 bata";items[14]="Mode: "+(survival?"Survival":"Kreatif");new android.app.AlertDialog.Builder(MainActivity.this).setTitle("Inventori / crafting").setItems(items,(dialog,k)->{if(k<12)selected=k+1;else if(k==12&&inventory[5]>0){inventory[5]--;inventory[12]+=4;}else if(k==13&&inventory[3]>=4){inventory[3]-=4;inventory[9]+=4;}else if(k==14)survival=!survival;else android.widget.Toast.makeText(MainActivity.this,"Bahan tidak cukup",0).show();save();}).show();}
        boolean solid(float a,float b,float d){return block((int)Math.floor(a),(int)Math.floor(b),(int)Math.floor(d))!=0;}
        boolean fits(float a,float b,float d){for(float u:new float[]{-.27f,.27f})for(float v:new float[]{-.27f,.27f})for(float h:new float[]{.05f,.9f,1.65f})if(block((int)Math.floor(a+u),(int)Math.floor(b+h),(int)Math.floor(d+v))!=0 && block((int)Math.floor(a+u),(int)Math.floor(b+h),(int)Math.floor(d+v))!=7)return false;return b>=0;}
        void update(float dt){clock+=dt;float speed=4*dt;float dx=(float)(Math.sin(yaw)*(-my)+Math.cos(yaw)*mx)*speed,dz=(float)(Math.cos(yaw)*(-my)-Math.sin(yaw)*mx)*speed;
          float len=(float)Math.sqrt(mx*mx+my*my);if(len>1){dx/=len;dz/=len;} if(x+dx>.3f&&x+dx<W-.3f&&fits(x+dx,y,z))x+=dx;if(z+dz>.3f&&z+dz<D-.3f&&fits(x,y,z+dz))z+=dz;vy-=20*dt;float ny=y+vy*dt;if(fits(x,ny,z)){y=ny;ground=false;}else{ground=vy<0;vy=0;}if(y<0){x=24.5f;z=24.5f;y=22;vy=0;}}
        // DDA ray traversal. hit contains block position and previous empty cell.
        int[] hit=new int[6];
        int ray(float ox,float oy,float oz,float dx,float dy,float dz,float limit,boolean target){
          int a=(int)Math.floor(ox),b=(int)Math.floor(oy),d=(int)Math.floor(oz);int sx=dx>0?1:-1,sy=dy>0?1:-1,sz=dz>0?1:-1;
          float ax=dx==0?1e9f:Math.abs(1/dx),ay=dy==0?1e9f:Math.abs(1/dy),az=dz==0?1e9f:Math.abs(1/dz);
          float tx=dx==0?1e9f:(dx>0?a+1-ox:ox-a)*ax,ty=dy==0?1e9f:(dy>0?b+1-oy:oy-b)*ay,tz=dz==0?1e9f:(dz>0?d+1-oz:oz-d)*az;
          float t=0;int face=0,pa=a,pb=b,pd=d;
          while(t<limit){int id=block(a,b,d);if(id!=0){if(target){hit[0]=a;hit[1]=b;hit[2]=d;hit[3]=pa;hit[4]=pb;hit[5]=pd;return id;}
             int base=colors[id];float shade=face==1?1f:face==0?.77f:.88f; if(face==1&&sy>0)shade=.56f;
             int noise=((a*73856093)^(b*19349663)^(d*83492791))&15;shade*=.93f+noise*.009f;
             if(effects){
               // Local ambient occlusion and a short directional sun visibility probe.
               int above=block(a,b+1,d); if(above!=0&&above!=7)shade*=.75f;
               if(face==1&&sy<0){for(int q=1;q<=4;q++){int v=block(a-q,b+q,d-q);if(v!=0&&v!=7){shade*=.66f;break;}}}
               if(id==6){shade*=.94f+.08f*(float)Math.sin(clock*1.8+a*.7+d*.5);}
               if(id==7){shade*=.90f+.13f*(float)Math.sin(a*1.3+d*1.7+clock*2);}
             }
             shade*=Math.max(.38f,1-t*.024f);
             int rr=(int)(((base>>16)&255)*shade),gg=(int)(((base>>8)&255)*shade),bb=(int)((base&255)*shade);return 0xff000000|(rr<<16)|(gg<<8)|bb;}
            pa=a;pb=b;pd=d;if(tx<ty&&tx<tz){t=tx;tx+=ax;a+=sx;face=0;}else if(ty<tz){t=ty;ty+=ay;b+=sy;face=1;}else{t=tz;tz+=az;d+=sz;face=2;}}
          return 0xff91c9ed;
        }
        void action(boolean place){float cp=(float)Math.cos(pitch),dx=(float)Math.sin(yaw)*cp,dy=(float)Math.sin(pitch),dz=(float)Math.cos(yaw)*cp;
          if(ray(x,y+1.55f,z,dx,dy,dz,5,true)!=0){if(!place){int id=block(hit[0],hit[1],hit[2]);if(survival&&id!=7)inventory[id]++;put(hit[0],hit[1],hit[2],0);}else{int a=hit[3],b=hit[4],d=hit[5];if(block(a,b,d)==0&&(!survival||inventory[selected]>0)){put(a,b,d,selected);if(!fits(x,y,z))put(a,b,d,0);else if(survival)inventory[selected]--;}}}}
        protected void onDraw(Canvas canvas){c=canvas;long now=System.nanoTime();float dt=lastTime==0?0:Math.min(.05f,(now-lastTime)/1e9f);lastTime=now;update(dt);
          rx=x;ry=y+1.55f;rz=z;ra=yaw;rp=pitch;rt=clock;rr=rain;re=effects;
          float w=getWidth(),h=getHeight();
          p.setColor(0x99ffffff);p.setStrokeWidth(3);c.drawLine(w/2-9,h/2,w/2+9,h/2,p);c.drawLine(w/2,h/2-9,w/2,h/2+9,p);
          control(w*.12f,h*.78f,h*.13f,"MOVE");control(w*.92f,h*.70f,h*.075f,"BREAK");control(w*.82f,h*.84f,h*.075f,"PLACE");control(w*.93f,h*.91f,h*.07f,"JUMP");
          control(w*.08f,h*.12f,h*.065f,rain?"RAIN ON":"RAIN OFF");control(w*.92f,h*.12f,h*.065f,"MENU");control(w*.5f,h*.10f,h*.06f,"ITEM");
          float size=h*.08f,start=w/2-3.5f*size;for(int k=1;k<=12;k++){int row=(k-1)/6,slot=(k-1)%6;float l=w/2-3*size+slot*size,top=h-(2-row)*size;p.setColor(k==selected?0xffffffff:0x99aaaaaa);c.drawRect(l,top,l+size-3,top+size,p);p.setColor(0xff000000|colors[k]);c.drawRect(l+5,top+5,l+size-8,top+size-5,p);if(survival){p.setColor(0xffffffff);p.setTextSize(size*.27f);p.setTextAlign(Paint.Align.RIGHT);c.drawText(""+inventory[k],l+size-5,top+size-3,p);}}postInvalidateOnAnimation();}
        void control(float a,float b,float r,String label){p.setColor(0x66555555);c.drawCircle(a,b,r,p);p.setColor(0xffffffff);p.setTextSize(r*.35f);p.setTextAlign(Paint.Align.CENTER);c.drawText(label,a,b+r*.12f,p);}
        public boolean onTouchEvent(MotionEvent e){int act=e.getActionMasked(),i=e.getActionIndex(),id=e.getPointerId(i);float w=getWidth(),h=getHeight(),a=e.getX(i),b=e.getY(i);
          if(act==MotionEvent.ACTION_DOWN||act==MotionEvent.ACTION_POINTER_DOWN){if(b>h*.84f&&a>w/2-3*h*.08f&&a<w/2+3*h*.08f){int slot=(int)((a-w/2+3*h*.08f)/(h*.08f));int row=b<h*.92f?0:1;selected=Math.min(12,Math.max(1,row*6+slot+1));}else if(b<h*.22f&&a>w*.4f&&a<w*.6f){craftMenu();}else if(b<h*.22f&&a>w*.8f){new android.app.AlertDialog.Builder(MainActivity.this).setTitle("VOXEL CRAFT").setItems(new String[]{"Grafik: Hemat 320px lebar","Grafik: Seimbang 640px lebar","Grafik: Tinggi 960px lebar","Grafik: Ultra 1440px lebar",rain?"Matikan hujan":"Nyalakan hujan","Simpan dunia","Inventori / crafting","Kembali"},(dialog,which)->{if(which<4)setQuality(which);else if(which==4)rain=!rain;else if(which==5)save();else if(which==6)craftMenu();}).show();}else if(b<h*.22f&&a<w*.2f){rain=!rain;}else if(b>h*.65f&&a<w*.3f){moveId=id;mx=(a-w*.12f)/(h*.13f);my=(b-h*.78f)/(h*.13f);}else if(b>h*.88f&&a>w*.88f){if(ground)vy=8;}else if(a>w*.88f&&b>h*.86f){if(ground)vy=8;}else if(a>w*.73f&&a<w*.89f&&b>h*.76f){action(true);}else if(a>w*.86f&&b>h*.55f){action(false);}else{lookId=id;lastX=a;lastY=b;}}
          else if(act==MotionEvent.ACTION_MOVE){int m=e.findPointerIndex(moveId);if(moveId!=-1&&m>=0){mx=Math.max(-1,Math.min(1,(e.getX(m)-w*.12f)/(h*.13f)));my=Math.max(-1,Math.min(1,(e.getY(m)-h*.78f)/(h*.13f)));}int l=e.findPointerIndex(lookId);if(lookId!=-1&&l>=0){float nx=e.getX(l),ny=e.getY(l);yaw+=(nx-lastX)*.006f;pitch=Math.max(-1.35f,Math.min(1.35f,pitch-(ny-lastY)*.006f));lastX=nx;lastY=ny;}}
          else if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_POINTER_UP||act==MotionEvent.ACTION_CANCEL){if(id==moveId||act==MotionEvent.ACTION_CANCEL){moveId=-1;mx=my=0;}if(id==lookId||act==MotionEvent.ACTION_CANCEL)lookId=-1;}return true;}
    }
}
