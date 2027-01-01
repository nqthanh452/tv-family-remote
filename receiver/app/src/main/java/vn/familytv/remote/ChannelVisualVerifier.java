package vn.familytv.remote;
import java.security.MessageDigest;
import java.util.Base64;
/** TXP Ultra 1280x720, VTVgo version 316 only. Capture only channel-row stripe,
 * compare one-way fingerprints of channel digit masks and verify white focus.
 * Unknown layout or logo returns false. No image is retained or transmitted. */
final class ChannelVisualVerifier {
 static final String CAPTURE="screencap | dd bs=5120 skip=592 count=58 2>/dev/null | gzip -c | base64";
 static final String[] HASH={"15f1ad65ff61cca3","eb674564c820f12f","09b96b59f7d3de8e","b3580e555a20878d"};
 static boolean verify(String encoded,int n)throws Exception{
  if(n<1||n>4)return false;
  byte[] raw=new byte[5120*58];try(java.io.DataInputStream in=new java.io.DataInputStream(new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(Base64.getMimeDecoder().decode(encoded))))){in.readFully(raw);if(in.read()!=-1)return false;}
  if(raw.length!=5120*58){System.out.println("FamilyRemote stripe length "+raw.length);return false;}
  int x=130+142*(n-1),white=0;MessageDigest sha=MessageDigest.getInstance("SHA-256");
  for(int y=615;y<650;y++)for(int i=x;i<x+22;i++){int a=16+((y-592)*1280+i)*4,r=raw[a]&255,g=raw[a+1]&255,b=raw[a+2]&255;sha.update((byte)(r>150&&r>g+55&&r>b+55?1:0));}
  StringBuilder hex=new StringBuilder();for(byte b:sha.digest())hex.append(String.format("%02x",b&255));
  if(!hex.toString().startsWith(HASH[n-1])){System.out.println("FamilyRemote channel fingerprint mismatch");return false;}
  for(int y=592;y<598;y++)for(int i=92+142*(n-1);i<122+142*(n-1);i++){int a=16+((y-592)*1280+i)*4;if((raw[a]&255)>225&&(raw[a+1]&255)>225&&(raw[a+2]&255)>225)white++;}
  System.out.println("FamilyRemote focus white "+white);return white>=150;
 }
}
