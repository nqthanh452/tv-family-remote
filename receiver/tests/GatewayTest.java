package vn.familytv.remote;
import java.io.*;import java.nio.charset.StandardCharsets;
public class GatewayTest{
 static final String TOKEN="test-pairing-token-only";
 static String run(Gateway g,String req)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();g.handle(new ByteArrayInputStream(req.getBytes(StandardCharsets.UTF_8)),out);return out.toString("UTF-8");}
 static String post(String origin,String token,String data){return "POST /command HTTP/1.1\r\nOrigin: "+origin+"\r\nContent-Type: application/json\r\nX-Remote-Token: "+token+"\r\nContent-Length: "+data.getBytes(StandardCharsets.UTF_8).length+"\r\n\r\n"+data;}
 static void ok(boolean x,String why){if(!x)throw new AssertionError(why);}
 public static void main(String[] a)throws Exception{int[] hits={0};Gateway g=new Gateway(TOKEN,(t,v)->{hits[0]++;if(!t.equals("text"))throw new IllegalArgumentException("bad type");return "OK "+v;});String b="{\"type\":\"text\",\"value\":\"Mở YouTube\"}";
 ok(run(g,post(Gateway.WEB_ORIGIN,TOKEN,b)).contains("200 OK"),"auth");ok(hits[0]==1,"one dispatch");ok(run(g,post("https://evil.example",TOKEN,b)).contains("403"),"origin guard");ok(run(g,post(Gateway.WEB_ORIGIN,"wrong",b)).contains("403"),"auth guard");ok(hits[0]==1,"no dispatch on reject");ok(run(g,"OPTIONS /command HTTP/1.1\r\nOrigin: "+Gateway.WEB_ORIGIN+"\r\n\r\n").contains("Access-Control-Allow-Private-Network: true"),"PNA preflight");ok(run(g,post(Gateway.WEB_ORIGIN,TOKEN,"{\"type\":\"key\",\"value\":\"bad\"}")).contains("400"),"unknown handler");ok(run(g,post(Gateway.WEB_ORIGIN,TOKEN,"x")).contains("400"),"invalid JSON");System.out.println("8 HTTP pairing/CORS checks passed");}
}
