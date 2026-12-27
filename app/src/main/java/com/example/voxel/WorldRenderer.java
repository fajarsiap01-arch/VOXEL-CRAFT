package com.example.voxel;
import android.opengl.*;
import java.nio.*;
import static android.opengl.GLES20.*;

// Low-resolution GPU voxel ray caster. All lighting is computed in the fragment shader.
public class WorldRenderer implements GLSurfaceView.Renderer {
 final MainActivity.Game game; int program,tex,position,uploaded=-1; float aspect=1;
 final FloatBuffer quad=ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
 final ByteBuffer data=ByteBuffer.allocateDirect(48*1536*4);
 WorldRenderer(MainActivity.Game g){game=g;quad.put(new float[]{-1,-1,1,-1,-1,1,1,1}).position(0);}
 String vertex="attribute vec2 a; varying vec2 uv; void main(){uv=a;gl_Position=vec4(a,0.,1.);}";
 String fragment=""+
 "precision highp float; varying vec2 uv; uniform sampler2D world; uniform vec3 eye; uniform vec2 ang; uniform float tm,aspect,rain,fx;\n"+
 "float block(vec3 p){if(p.x<0.||p.x>=48.||p.y<0.||p.y>=32.||p.z<0.||p.z>=48.)return 0.;return floor(texture2D(world,vec2((p.x+.5)/48.,(p.y*48.+p.z+.5)/1536.)).r*255.+.5);}\n"+
 "float hash(vec3 p){return fract(sin(dot(p,vec3(12.9898,78.233,37.719)))*43758.5453);}\n"+
 "vec3 palette(float id){if(id<1.5)return vec3(.38,.63,.22);if(id<2.5)return vec3(.49,.32,.19);if(id<3.5)return vec3(.49,.50,.53);if(id<4.5)return vec3(.76,.65,.40);if(id<5.5)return vec3(.39,.24,.12);if(id<6.5)return vec3(.23,.52,.20);return vec3(.12,.49,.67);}\n"+
 "vec3 sky(vec3 d){float s=max(dot(d,normalize(vec3(-.45,.72,.36))),0.);return mix(vec3(.57,.76,.89),vec3(.19,.48,.79),clamp(d.y,0.,1.))+vec3(1.,.83,.57)*pow(s,48.)*.6;}\n"+
 "vec3 trace(vec3 ro,vec3 rd,out float dist,out float material,out vec3 normal){vec3 cell=floor(ro),sg=sign(rd),inv=1./max(abs(rd),vec3(.0001));vec3 side=(mix(fract(ro),1.-fract(ro),step(vec3(0.),rd)))*inv;vec3 n=vec3(0.);float t=0.;float id=0.;\n"+
 "for(int i=0;i<96;i++){id=block(cell);if(id>.5)break;if(side.x<side.y&&side.x<side.z){t=side.x;side.x+=inv.x;cell.x+=sg.x;n=vec3(-sg.x,0.,0.);}else if(side.y<side.z){t=side.y;side.y+=inv.y;cell.y+=sg.y;n=vec3(0.,-sg.y,0.);}else{t=side.z;side.z+=inv.z;cell.z+=sg.z;n=vec3(0.,0.,-sg.z);}if(t>40.)break;}\n"+
 "dist=t;material=id;normal=n;if(id<.5||t>40.){material=0.;return sky(rd);}vec3 pos=ro+rd*t;vec3 col=palette(id);float light=.65+.35*max(dot(n,normalize(vec3(-.45,.72,.36))),0.);float noise=hash(floor(pos*8.+n*.02));col*=light*(.88+.22*noise);float tile=hash(floor(pos*4.+n*.02));float grain=hash(floor(pos*16.+n*.02));col*=.82+.22*tile+.10*grain;vec3 f=fract(pos);float edge=1.;if(abs(n.x)>.5)edge=min(min(f.y,1.-f.y),min(f.z,1.-f.z));else if(abs(n.y)>.5)edge=min(min(f.x,1.-f.x),min(f.z,1.-f.z));else edge=min(min(f.x,1.-f.x),min(f.y,1.-f.y));col*=mix(.78,1.,smoothstep(.0,.045,edge));if(id<1.5&&abs(n.y)<.5&&fract(pos.y)>.78)col=mix(col,vec3(.32,.56,.18),.72);if(id>4.5&&id<5.5){float bark=fract((abs(n.x)>.5?pos.z:pos.x)*12.);col*=.78+.25*step(.22,bark);}if(id>2.5&&id<3.5)col*=.85+.22*hash(floor(pos*vec3(3.,6.,3.)));\n"+
 "if(fx>.5){vec3 sun=normalize(vec3(-.45,.72,.36));for(int j=1;j<=5;j++){float b=block(floor(pos+n*.03+sun*float(j)*.8));if(b>.5&&b<6.5){col*=.64;break;}}if(id>5.5&&id<6.5)col*=.94+.09*sin(tm*1.8+pos.x*2.+pos.z);if(id<1.5&&n.y>.5){float blade=sin(pos.x*28.+pos.z*19.+sin(tm*1.7+pos.z)*1.8);col*=.96+.06*blade;}}\n"+
 "return mix(col,sky(rd),1.-exp(-t*.027));}\n"+
 "void main(){float cy=cos(ang.x),sy=sin(ang.x),cp=cos(ang.y),sp=sin(ang.y);float v=uv.y*.56,u=uv.x*.56*aspect;vec3 rd=normalize(vec3(sy*(cp-v*sp)+cy*u,sp+v*cp,cy*(cp-v*sp)-sy*u));float t,id;vec3 n;vec3 col=trace(eye,rd,t,id,n);vec3 sun=normalize(vec3(-.45,.72,.36));\n"+
 "if(fx>.5){if(id>6.5){vec3 pos=eye+rd*t;vec3 wn=normalize(n+vec3(.09*sin(pos.x*3.+tm*1.5),0.,.09*cos(pos.z*3.+tm*1.7)));vec3 refl=reflect(rd,wn);float rt,ri;vec3 rn;vec3 rc=trace(pos+n*.05,refl,rt,ri,rn);float fres=pow(1.-max(dot(-rd,wn),0.),3.);col=mix(col,rc,.24+.55*fres);if(rain>.5){float ripple=sin(length(fract(pos.xz*1.7)-.5)*35.-tm*8.);col+=.035*ripple;}}\n"+
 "float glow=pow(max(dot(rd,sun),0.),24.);col+=vec3(1.,.78,.43)*glow*.16;float bloom=pow(max(dot(rd,sun),0.),8.);col+=vec3(1.,.82,.57)*bloom*.09;float shaft=pow(max(dot(rd,sun),0.),10.)*(.5+.5*sin(rd.x*36.+rd.z*12.));col+=vec3(.9,.77,.55)*shaft*.035;\n"+
 "if(rain>.5){vec2 p=uv*vec2(85.,32.);p.x+=p.y*.18;p.y+=tm*9.;float streak=step(.97,hash(vec3(floor(p),2.)))*step(fract(p.x),.12);col=mix(col,vec3(.7,.8,.9),streak*.45);}\n"+
 "}gl_FragColor=vec4(col,1.);}";
 int shader(int type,String src){int s=glCreateShader(type);glShaderSource(s,src);glCompileShader(s);int[] ok=new int[1];glGetShaderiv(s,GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new RuntimeException(glGetShaderInfoLog(s));return s;}
 public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 unused,javax.microedition.khronos.egl.EGLConfig config){program=glCreateProgram();glAttachShader(program,shader(GL_VERTEX_SHADER,vertex));glAttachShader(program,shader(GL_FRAGMENT_SHADER,fragment));glLinkProgram(program);int[] ok=new int[1];glGetProgramiv(program,GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new RuntimeException(glGetProgramInfoLog(program));int[] a=new int[1];glGenTextures(1,a,0);tex=a[0];glBindTexture(GL_TEXTURE_2D,tex);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);uploaded=-1;position=glGetAttribLocation(program,"a");}
 public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 unused,int w,int h){aspect=(float)w/h;glViewport(0,0,w,h);}
 int loc(String n){return glGetUniformLocation(program,n);}
 public void onDrawFrame(javax.microedition.khronos.opengles.GL10 unused){glUseProgram(program);glBindTexture(GL_TEXTURE_2D,tex);int rev=game.revision;if(rev!=uploaded){data.clear();for(byte b:game.world){data.put(b);data.put((byte)0);data.put((byte)0);data.put((byte)255);}data.position(0);glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,48,1536,0,GL_RGBA,GL_UNSIGNED_BYTE,data);uploaded=rev;}
 glUniform3f(loc("eye"),game.rx,game.ry,game.rz);glUniform2f(loc("ang"),game.ra,game.rp);glUniform1f(loc("tm"),game.rt);glUniform1f(loc("aspect"),aspect);glUniform1f(loc("rain"),game.rr?1:0);glUniform1f(loc("fx"),game.re?1:0);quad.position(0);glEnableVertexAttribArray(position);glVertexAttribPointer(position,2,GL_FLOAT,false,0,quad);glDrawArrays(GL_TRIANGLE_STRIP,0,4);}
}
