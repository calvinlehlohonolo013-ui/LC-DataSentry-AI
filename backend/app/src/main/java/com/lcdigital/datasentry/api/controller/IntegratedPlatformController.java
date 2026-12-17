package com.lcdigital.datasentry.api.controller;

import com.lcdigital.datasentry.util.DatabaseConnection;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/**
 * Integrated REST endpoints for the nine LC DataSentry AI feature areas.
 * All database access uses the project's existing DatabaseConnection class.
 * All user-owned data queries are scoped to the authenticated user ID.
 */
@RestController
@RequestMapping("/api/platform")
public class IntegratedPlatformController {

    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    /** Dashboard: combines datasets, analyses, anomalies, payments and audit activity. */
    @GetMapping("/dashboard")
    public ResponseEntity<?> dashboard(Authentication auth) {
        long uid = userId(auth);
        Map<String, Object> out = new LinkedHashMap<>();
        try (Connection c = DatabaseConnection.getConnection()) {
            out.put("datasets", count(c, "SELECT COUNT(*) FROM datasets WHERE user_id=?", uid));
            out.put("analyses", count(c, "SELECT COUNT(*) FROM analysis_results WHERE user_id=?", uid));
            out.put("anomalies", count(c, "SELECT COUNT(*) FROM anomalies a JOIN analysis_results r ON r.analysis_id=a.analysis_id WHERE r.user_id=?", uid));
            out.put("activeSubscriptions", count(c, "SELECT COUNT(*) FROM subscriptions WHERE user_id=? AND subscription_status='ACTIVE'", uid));
            out.put("payments", count(c, "SELECT COUNT(*) FROM payments WHERE user_id=?", uid));
            out.put("auditEvents", count(c, "SELECT COUNT(*) FROM audit_logs WHERE user_id=?", uid));
            out.put("recentAnalyses", rows(c, "SELECT analysis_id,dataset_id,analysis_status,quality_score,missing_values,invalid_values,duplicate_records,statistical_anomalies,completed_at FROM analysis_results WHERE user_id=? ORDER BY analysis_id DESC LIMIT 10", uid));
            out.put("status", "SUCCESS");
            return ResponseEntity.ok(out);
        } catch (SQLException e) { return error(HttpStatus.INTERNAL_SERVER_ERROR, "Dashboard could not be loaded."); }
    }

    /** Retrieves the individual anomaly records already saved for one owned analysis. */
    @GetMapping("/analyses/{analysisId}/anomalies")
    public ResponseEntity<?> anomalies(@PathVariable long analysisId, Authentication auth) {
        long uid = userId(auth);
        try (Connection c = DatabaseConnection.getConnection()) {
            if (!ownsAnalysis(c, analysisId, uid)) return error(HttpStatus.NOT_FOUND, "Analysis not found.");
            return ResponseEntity.ok(Map.of("analysisId", analysisId,
                    "anomalies", rows(c, "SELECT anomaly_id,source_row_number,column_name,detected_value,anomaly_type,severity,description FROM anomalies WHERE analysis_id=? ORDER BY anomaly_id", analysisId)));
        } catch (SQLException e) { return error(HttpStatus.INTERNAL_SERVER_ERROR, "Anomalies could not be loaded."); }
    }

    /** Exports a stored analysis summary as CSV, HTML or a small valid PDF document. */
    @GetMapping("/reports/{analysisId}")
    public ResponseEntity<byte[]> report(@PathVariable long analysisId,
            @RequestParam(defaultValue = "csv") String format, Authentication auth) {
        long uid = userId(auth);
        try (Connection c = DatabaseConnection.getConnection()) {
            if (!ownsAnalysis(c, analysisId, uid)) return ResponseEntity.notFound().build();
            List<Map<String,Object>> data = rows(c, "SELECT analysis_id,dataset_id,analysis_status,quality_score,missing_values,invalid_values,duplicate_records,duplicate_customer_ids,statistical_anomalies,cluster_count,silhouette_score,started_at,completed_at FROM analysis_results WHERE analysis_id=?", analysisId);
            if (data.isEmpty()) return ResponseEntity.notFound().build();
            Map<String,Object> a = data.get(0);
            String f = format.toLowerCase(Locale.ROOT);
            byte[] body; String type; String name;
            if (f.equals("html")) {
                StringBuilder h = new StringBuilder("<!doctype html><html><head><meta charset='utf-8'><title>LC DataSentry AI Report</title></head><body><h1>LC DataSentry AI</h1><h2>Analysis #"+analysisId+"</h2><table border='1' cellpadding='6'>");
                a.forEach((k,v) -> h.append("<tr><th>").append(escape(k)).append("</th><td>").append(escape(String.valueOf(v))).append("</td></tr>"));
                h.append("</table></body></html>"); body=h.toString().getBytes(StandardCharsets.UTF_8); type="text/html"; name="datasentry-analysis-"+analysisId+".html";
            } else if (f.equals("pdf")) {
                StringBuilder t = new StringBuilder("LC DataSentry AI - Analysis #"+analysisId+"\n");
                a.forEach((k,v) -> t.append(k).append(": ").append(v).append("\n"));
                body = simplePdf(t.toString()); type="application/pdf"; name="datasentry-analysis-"+analysisId+".pdf";
            } else if (f.equals("csv")) {
                StringBuilder s = new StringBuilder("field,value\r\n");
                a.forEach((k,v) -> s.append(csv(k)).append(',').append(csv(String.valueOf(v))).append("\r\n"));
                body=s.toString().getBytes(StandardCharsets.UTF_8); type="text/csv"; name="datasentry-analysis-"+analysisId+".csv";
            } else return ResponseEntity.badRequest().build();
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(type))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\""+name+"\"").body(body);
        } catch (SQLException e) { return ResponseEntity.internalServerError().build(); }
    }

    /** Starts or continues a saved chatbot conversation and stores both messages. */
    @PostMapping("/chat")
    public ResponseEntity<?> chat(@RequestBody Map<String,Object> request, Authentication auth) {
        long uid=userId(auth); String message=String.valueOf(request.getOrDefault("message", "")).trim();
        if (message.isBlank() || message.length()>4000) return error(HttpStatus.BAD_REQUEST,"Message is required and must be under 4,000 characters.");
        try (Connection c=DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            long conversationId;
            Object supplied=request.get("conversationId");
            if (supplied instanceof Number n && n.longValue()>0) {
                conversationId=n.longValue();
                try (PreparedStatement p=c.prepareStatement("SELECT conversation_id FROM chatbot_conversations WHERE conversation_id=? AND user_id=?")) { p.setLong(1,conversationId);p.setLong(2,uid);try(ResultSet r=p.executeQuery()){if(!r.next()){c.rollback();return error(HttpStatus.NOT_FOUND,"Conversation not found.");}} }
            } else {
                try (PreparedStatement p=c.prepareStatement("INSERT INTO chatbot_conversations(user_id,title) VALUES(?,?)",Statement.RETURN_GENERATED_KEYS)) {p.setLong(1,uid);p.setString(2,message.length()>80?message.substring(0,80):message);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();conversationId=r.getLong(1);}}
            }
            insertMessage(c,conversationId,"USER",message);
            String answer=chatAnswer(c,uid,message);
            insertMessage(c,conversationId,"ASSISTANT",answer);
            c.commit();
            return ResponseEntity.ok(Map.of("conversationId",conversationId,"answer",answer,"mode","LOCAL_DATA_ASSISTANT","note","This is a local rule-based assistant; connect an AI provider for generative answers."));
        } catch (SQLException e) { return error(HttpStatus.INTERNAL_SERVER_ERROR,"Chat message could not be saved."); }
    }

    /** Lists the current user's saved chatbot conversations. */
    @GetMapping("/chat/conversations")
    public ResponseEntity<?> conversations(Authentication auth) {
        try(Connection c=DatabaseConnection.getConnection()) { return ResponseEntity.ok(rows(c,"SELECT conversation_id,title,conversation_status,created_at,updated_at FROM chatbot_conversations WHERE user_id=? ORDER BY updated_at DESC LIMIT 100",userId(auth))); }
        catch(SQLException e){return error(HttpStatus.INTERNAL_SERVER_ERROR,"Conversations could not be loaded.");}
    }

    /** Returns active subscription plans, including the seeded FREE and PREMIUM_MONTHLY plans. */
    @GetMapping("/subscriptions/plans")
    public ResponseEntity<?> plans() {
        try(Connection c=DatabaseConnection.getConnection()) {return ResponseEntity.ok(rows(c,"SELECT plan_id,plan_code,plan_name,description,price,currency,billing_interval FROM subscription_plans WHERE is_active=TRUE ORDER BY price",new Object[0]));}
        catch(SQLException e){return error(HttpStatus.INTERNAL_SERVER_ERROR,"Plans could not be loaded.");}
    }

    /** Creates a pending subscription/payment and requests a real Stripe Checkout Session. */
    @PostMapping("/subscriptions/checkout")
    public ResponseEntity<?> checkout(@RequestBody Map<String,Object> request, Authentication auth) {
        long uid=userId(auth); String code=String.valueOf(request.getOrDefault("planCode","PREMIUM_MONTHLY")); String stripe=System.getenv("DATASENTRY_STRIPE_SECRET_KEY");
        if(stripe==null||stripe.isBlank()) return error(HttpStatus.SERVICE_UNAVAILABLE,"Stripe is not configured. Set DATASENTRY_STRIPE_SECRET_KEY before accepting payments.");
        try(Connection c=DatabaseConnection.getConnection()) {
            long planId; double amount; String currency;
            try(PreparedStatement p=c.prepareStatement("SELECT plan_id,price,currency FROM subscription_plans WHERE plan_code=? AND is_active=TRUE")){p.setString(1,code);try(ResultSet r=p.executeQuery()){if(!r.next())return error(HttpStatus.BAD_REQUEST,"Unknown subscription plan.");planId=r.getLong(1);amount=r.getDouble(2);currency=r.getString(3);}}
            if(amount<=0) return error(HttpStatus.BAD_REQUEST,"The free plan does not require checkout.");
            long subId,paymentId;
            try(PreparedStatement p=c.prepareStatement("INSERT INTO subscriptions(user_id,plan_id,subscription_status,provider) VALUES(?,?,'PENDING','STRIPE')",Statement.RETURN_GENERATED_KEYS)){p.setLong(1,uid);p.setLong(2,planId);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();subId=r.getLong(1);}}
            try(PreparedStatement p=c.prepareStatement("INSERT INTO payments(user_id,subscription_id,amount,currency,payment_status,provider,payment_description) VALUES(?,?,?,?,'PENDING','STRIPE',?)",Statement.RETURN_GENERATED_KEYS)){p.setLong(1,uid);p.setLong(2,subId);p.setBigDecimal(3,java.math.BigDecimal.valueOf(amount));p.setString(4,currency);p.setString(5,"LC DataSentry AI subscription "+code);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();paymentId=r.getLong(1);}}
            String form="mode=subscription&success_url="+enc(String.valueOf(request.getOrDefault("successUrl","https://example.com/payment/success")))+"&cancel_url="+enc(String.valueOf(request.getOrDefault("cancelUrl","https://example.com/payment/cancel")))+"&line_items[0][quantity]=1&line_items[0][price_data][currency]="+enc(currency.toLowerCase(Locale.ROOT))+"&line_items[0][price_data][unit_amount]="+Math.round(amount*100)+"&line_items[0][price_data][recurring][interval]=month&line_items[0][price_data][product_data][name]="+enc("LC DataSentry AI "+code)+"&client_reference_id="+paymentId+"&metadata[payment_id]="+paymentId+"&metadata[subscription_id]="+subId;
            HttpRequest req=HttpRequest.newBuilder(URI.create("https://api.stripe.com/v1/checkout/sessions")).header("Authorization","Bearer "+stripe).header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form)).build();
            HttpResponse<String> response=http.send(req,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()<200||response.statusCode()>=300) return error(HttpStatus.BAD_GATEWAY,"Stripe could not create checkout. Pending records were retained for review.");
            Map<?,?> result=json.readValue(response.body(),Map.class); String session=String.valueOf(result.get("id")); String url=String.valueOf(result.get("url"));
            try(PreparedStatement p=c.prepareStatement("UPDATE payments SET provider_transaction_reference=? WHERE payment_id=?")){p.setString(1,session);p.setLong(2,paymentId);p.executeUpdate();}
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("paymentId",paymentId,"subscriptionId",subId,"checkoutUrl",url,"status","PENDING"));
        }catch(Exception e){return error(HttpStatus.BAD_GATEWAY,"Checkout could not be created. Check Stripe configuration and server logs.");}
    }

    /** Verifies Stripe's signed webhook before activating a subscription. */
    @PostMapping(value="/payments/stripe-webhook", consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> stripeWebhook(@RequestBody String body,@RequestHeader(value="Stripe-Signature",required=false) String signature) {
        String secret=System.getenv("DATASENTRY_STRIPE_WEBHOOK_SECRET");
        if(secret==null||signature==null||!verifyStripe(body,signature,secret)) return error(HttpStatus.UNAUTHORIZED,"Invalid Stripe webhook signature.");
        try {
            Map<?,?> event=json.readValue(body,Map.class); String eventId=String.valueOf(event.get("id")); if(!"checkout.session.completed".equals(event.get("type"))) return ResponseEntity.ok(Map.of("received",true,"ignored",true));
            Map<?,?> data=(Map<?,?>)event.get("data"); Map<?,?> object=(Map<?,?>)data.get("object"); Map<?,?> metadata=(Map<?,?>)object.get("metadata");
            long paymentId=Long.parseLong(String.valueOf(metadata.get("payment_id"))); long subId=Long.parseLong(String.valueOf(metadata.get("subscription_id")));
            try(Connection c=DatabaseConnection.getConnection()) {c.setAutoCommit(false);try(PreparedStatement p=c.prepareStatement("INSERT INTO platform_webhook_events(event_id,event_type) VALUES(?,?)")){p.setString(1,eventId);p.setString(2,String.valueOf(event.get("type")));p.executeUpdate();}catch(SQLException duplicate){c.rollback();if("23000".equals(duplicate.getSQLState()))return ResponseEntity.ok(Map.of("received",true,"duplicate",true));throw duplicate;}try(PreparedStatement p=c.prepareStatement("UPDATE payments SET payment_status='COMPLETED',paid_at=CURRENT_TIMESTAMP WHERE payment_id=? AND payment_status='PENDING'")){p.setLong(1,paymentId);p.executeUpdate();}try(PreparedStatement p=c.prepareStatement("UPDATE subscriptions SET subscription_status='ACTIVE',start_date=CURRENT_TIMESTAMP,end_date=DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 1 MONTH) WHERE subscription_id=?")){p.setLong(1,subId);p.executeUpdate();}c.commit();}
            return ResponseEntity.ok(Map.of("received",true,"activated",true));
        }catch(Exception e){return error(HttpStatus.BAD_REQUEST,"Webhook payload could not be processed.");}
    }

    /** Sends email through Resend and records every attempt in notification_logs. */
    @PostMapping("/notifications/email")
    public ResponseEntity<?> email(@RequestBody Map<String,Object> body,Authentication auth) {return sendEmail(body,userId(auth));}

    /** Sends SMS through Twilio and records every attempt in notification_logs. */
    @PostMapping("/notifications/sms")
    public ResponseEntity<?> sms(@RequestBody Map<String,Object> body,Authentication auth) {return sendSms(body,userId(auth));}

    /** Executes DBSCAN, agglomerative hierarchical clustering, K-Means or Isolation Forest. */
    @PostMapping("/ml/run")
    public ResponseEntity<?> mlRun(@RequestBody Map<String,Object> body,Authentication auth) {
        long uid=userId(auth); long datasetId=number(body.get("datasetId"),-1); String model=String.valueOf(body.getOrDefault("model","DBSCAN")).toUpperCase(Locale.ROOT);
        Object raw=body.get("values"); if(!(raw instanceof List<?> list)||list.size()<2||list.size()>10000)return error(HttpStatus.BAD_REQUEST,"Provide between 2 and 10,000 numeric values.");
        double[] values=new double[list.size()]; try{for(int i=0;i<values.length;i++){values[i]=Double.parseDouble(String.valueOf(list.get(i)));if(!Double.isFinite(values[i]))throw new NumberFormatException();}}catch(Exception e){return error(HttpStatus.BAD_REQUEST,"All values must be finite numbers.");}
        try(Connection c=DatabaseConnection.getConnection()) {
            try(PreparedStatement p=c.prepareStatement("SELECT dataset_id FROM datasets WHERE dataset_id=? AND user_id=?")){p.setLong(1,datasetId);p.setLong(2,uid);try(ResultSet r=p.executeQuery()){if(!r.next())return error(HttpStatus.NOT_FOUND,"Dataset not found.");}}
            Map<String,Object> result=runAlgorithm(model,values,body); String metrics=json.writeValueAsString(result);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO ml_model_runs(dataset_id,model_name,model_version,run_status,parameters,metrics,started_at,completed_at) VALUES(?,?,?,'COMPLETED',?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",Statement.RETURN_GENERATED_KEYS)){p.setLong(1,datasetId);p.setString(2,model);p.setString(3,"1.0");p.setString(4,json.writeValueAsString(body));p.setString(5,metrics);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();result.put("modelRunId",r.getLong(1));}}
            audit(c,uid,"ML_MODEL_RUN","ML_MODEL_RUN",model); return ResponseEntity.ok(result);
        }catch(IllegalArgumentException e){return error(HttpStatus.BAD_REQUEST,e.getMessage());}catch(Exception e){return error(HttpStatus.INTERNAL_SERVER_ERROR,"ML run failed. Check the selected model and database.");}
    }

    /** Provides recent audit events to the authenticated user. */
    @GetMapping("/audit")
    public ResponseEntity<?> audit(Authentication auth) {try(Connection c=DatabaseConnection.getConnection()){return ResponseEntity.ok(rows(c,"SELECT audit_id,action,entity_type,entity_id,details,created_at FROM audit_logs WHERE user_id=? ORDER BY created_at DESC LIMIT 100",userId(auth)));}catch(SQLException e){return error(HttpStatus.INTERNAL_SERVER_ERROR,"Audit records could not be loaded.");}}

    // ----------------------- Notification providers -----------------------
    private ResponseEntity<?> sendEmail(Map<String,Object> b,long uid) {
        String to=str(b,"recipient"),subject=str(b,"subject"),message=str(b,"message"),key=System.getenv("DATASENTRY_RESEND_API_KEY"),from=System.getenv("DATASENTRY_EMAIL_FROM");
        if(to.isBlank()||subject.isBlank()||message.isBlank())return error(HttpStatus.BAD_REQUEST,"recipient, subject and message are required.");
        String status="FAILED",providerRef=null,err=null;
        try{if(key==null||from==null)throw new IllegalStateException("Resend API key or sender address is not configured.");Map<String,Object> payload=Map.of("from",from,"to",List.of(to),"subject",subject,"text",message);HttpRequest req=HttpRequest.newBuilder(URI.create("https://api.resend.com/emails")).header("Authorization","Bearer "+key).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();HttpResponse<String> res=http.send(req,HttpResponse.BodyHandlers.ofString());if(res.statusCode()<200||res.statusCode()>=300)throw new IllegalStateException("Email provider returned HTTP "+res.statusCode());Map<?,?> obj=json.readValue(res.body(),Map.class);providerRef=String.valueOf(obj.get("id"));status="SENT";}catch(Exception e){err=e.getMessage();}
        long id=logNotification(uid,"EMAIL",to,subject,message,status,"RESEND",providerRef,err);return ResponseEntity.status(status.equals("SENT")?200:503).body(Map.of("notificationId",id,"status",status,"provider", "RESEND","error",err==null?"":err));
    }
    private ResponseEntity<?> sendSms(Map<String,Object> b,long uid) {
        String to=str(b,"recipient"),message=str(b,"message"),sid=System.getenv("DATASENTRY_TWILIO_ACCOUNT_SID"),token=System.getenv("DATASENTRY_TWILIO_AUTH_TOKEN"),from=System.getenv("DATASENTRY_TWILIO_FROM");
        if(to.isBlank()||message.isBlank())return error(HttpStatus.BAD_REQUEST,"recipient and message are required.");String status="FAILED",ref=null,err=null;
        try{if(sid==null||token==null||from==null)throw new IllegalStateException("Twilio credentials are not configured.");String form="To="+enc(to)+"&From="+enc(from)+"&Body="+enc(message);String basic=Base64.getEncoder().encodeToString((sid+":"+token).getBytes(StandardCharsets.UTF_8));HttpRequest req=HttpRequest.newBuilder(URI.create("https://api.twilio.com/2010-04-01/Accounts/"+sid+"/Messages.json")).header("Authorization","Basic "+basic).header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form)).build();HttpResponse<String> res=http.send(req,HttpResponse.BodyHandlers.ofString());if(res.statusCode()<200||res.statusCode()>=300)throw new IllegalStateException("SMS provider returned HTTP "+res.statusCode());Map<?,?> obj=json.readValue(res.body(),Map.class);ref=String.valueOf(obj.get("sid"));status="SENT";}catch(Exception e){err=e.getMessage();}
        long id=logNotification(uid,"SMS",to,null,message,status,"TWILIO",ref,err);return ResponseEntity.status(status.equals("SENT")?200:503).body(Map.of("notificationId",id,"status",status,"provider","TWILIO","error",err==null?"":err));
    }

    // ----------------------------- ML algorithms -----------------------------
    private Map<String,Object> runAlgorithm(String model,double[] x,Map<String,Object> options) {
        Map<String,Object> out=new LinkedHashMap<>();out.put("model",model);out.put("records",x.length);
        switch(model){
            case "DBSCAN" -> {double eps=decimal(options.get("eps"),1.0);int min=Math.max(1,(int)number(options.get("minSamples"),2));int[] labels=dbscan(x,eps,min);out.put("labels",labels);out.put("clusters",Arrays.stream(labels).filter(v->v>=0).distinct().count());out.put("noisePoints",Arrays.stream(labels).filter(v->v==-1).count());}
            case "HIERARCHICAL" -> {int k=(int)number(options.get("clusters"),2);int[] labels=hierarchical(x,k);out.put("labels",labels);out.put("clusters",k);out.put("linkage","single-linkage agglomerative");}
            case "KMEANS" -> {int k=Math.max(2,Math.min((int)number(options.get("clusters"),2),x.length));int[] labels=kmeans(x,k);out.put("labels",labels);out.put("clusters",k);}
            case "ISOLATION_FOREST" -> {int trees=Math.max(50,Math.min(500,(int)number(options.get("trees"),100)));int[] flags=isolationForest(x,trees);out.put("anomalyFlags",flags);out.put("anomalies",Arrays.stream(flags).filter(v->v==1).count());out.put("trees",trees);}
            default -> throw new IllegalArgumentException("Supported models: DBSCAN, HIERARCHICAL, KMEANS, ISOLATION_FOREST.");
        }return out;
    }
    private int[] dbscan(double[] x,double eps,int min){int n=x.length;int[] labels=new int[n];Arrays.fill(labels,-2);int cluster=0;for(int i=0;i<n;i++){if(labels[i]!=-2)continue;List<Integer> near=neighbors(x,i,eps);if(near.size()<min){labels[i]=-1;continue;}labels[i]=cluster;ArrayDeque<Integer> q=new ArrayDeque<>(near);while(!q.isEmpty()){int j=q.remove();if(labels[j]==-1)labels[j]=cluster;if(labels[j]!=-2)continue;labels[j]=cluster;List<Integer> more=neighbors(x,j,eps);if(more.size()>=min)q.addAll(more);}cluster++;}return labels;}
    private List<Integer> neighbors(double[] x,int i,double eps){List<Integer> r=new ArrayList<>();for(int j=0;j<x.length;j++)if(Math.abs(x[i]-x[j])<=eps)r.add(j);return r;}
    private int[] hierarchical(double[] x,int k){List<List<Integer>> cs=new ArrayList<>();for(int i=0;i<x.length;i++)cs.add(new ArrayList<>(List.of(i)));while(cs.size()>k){double best=Double.MAX_VALUE;int ai=0,bi=1;for(int i=0;i<cs.size();i++)for(int j=i+1;j<cs.size();j++){double d=Double.MAX_VALUE;for(int a:cs.get(i))for(int b:cs.get(j))d=Math.min(d,Math.abs(x[a]-x[b]));if(d<best){best=d;ai=i;bi=j;}}cs.get(ai).addAll(cs.get(bi));cs.remove(bi);}int[] labels=new int[x.length];for(int i=0;i<cs.size();i++)for(int p:cs.get(i))labels[p]=i;return labels;}
    private int[] kmeans(double[] x,int k){double min=Arrays.stream(x).min().orElse(0),max=Arrays.stream(x).max().orElse(0);double[] cent=new double[k];for(int i=0;i<k;i++)cent[i]=min+(max-min)*(i+.5)/k;int[] lab=new int[x.length];for(int it=0;it<100;it++){boolean changed=false;double[] sum=new double[k];int[] count=new int[k];for(int i=0;i<x.length;i++){int b=0;for(int j=1;j<k;j++)if(Math.abs(x[i]-cent[j])<Math.abs(x[i]-cent[b]))b=j;if(lab[i]!=b)changed=true;lab[i]=b;sum[b]+=x[i];count[b]++;}for(int j=0;j<k;j++)if(count[j]>0)cent[j]=sum[j]/count[j];if(!changed)break;}return lab;}
    /** Isolation Forest: random isolation trees with average path-length anomaly scoring. */
    private int[] isolationForest(double[] x,int trees){Random random=new Random(42);double[] score=new double[x.length];int sample=Math.min(256,x.length);int height=(int)Math.ceil(Math.log(Math.max(2,sample))/Math.log(2));for(int t=0;t<trees;t++){int[] idx=new int[sample];for(int i=0;i<sample;i++)idx[i]=random.nextInt(x.length);for(int i=0;i<x.length;i++)score[i]+=path(x[i],x,idx,0,height,random);}double c=sample<=1?1:2*(Math.log(sample-1)+0.5772156649)-2.0*(sample-1)/sample;int[] flags=new int[x.length];for(int i=0;i<x.length;i++){double s=Math.pow(2,-(score[i]/trees)/Math.max(.1,c));flags[i]=s>.65?1:0;}return flags;}
    private double path(double v,double[] x,int[] ids,int depth,int max,Random r){if(depth>=max||ids.length<=1)return depth+2.0*(Math.log(Math.max(1,ids.length-1))+0.5772156649)-2.0*(Math.max(0,ids.length-1))/Math.max(1,ids.length);double lo=Double.MAX_VALUE,hi=-Double.MAX_VALUE;for(int i:ids){lo=Math.min(lo,x[i]);hi=Math.max(hi,x[i]);}if(lo==hi)return depth;double split=lo+r.nextDouble()*(hi-lo);List<Integer>a=new ArrayList<>(),b=new ArrayList<>();for(int i:ids)(x[i]<split?a:b).add(i);if(a.isEmpty()||b.isEmpty())return depth;return v<split?path(v,x,a.stream().mapToInt(i->i).toArray(),depth+1,max,r):path(v,x,b.stream().mapToInt(i->i).toArray(),depth+1,max,r);}

    // ------------------------------ SQL helpers ------------------------------
    private long userId(Authentication a){if(a==null)throw new SecurityException("Authentication required.");return Long.parseLong(a.getName());}
    private long count(Connection c,String sql,long id)throws SQLException{try(PreparedStatement p=c.prepareStatement(sql)){p.setLong(1,id);try(ResultSet r=p.executeQuery()){r.next();return r.getLong(1);}}}
    private List<Map<String,Object>> rows(Connection c,String sql,Object...args)throws SQLException{List<Map<String,Object>> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);try(ResultSet r=p.executeQuery()){ResultSetMetaData m=r.getMetaData();while(r.next()){Map<String,Object> row=new LinkedHashMap<>();for(int i=1;i<=m.getColumnCount();i++)row.put(m.getColumnLabel(i),r.getObject(i));out.add(row);}}}return out;}
    private boolean ownsAnalysis(Connection c,long id,long uid)throws SQLException{try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM analysis_results WHERE analysis_id=? AND user_id=?")){p.setLong(1,id);p.setLong(2,uid);try(ResultSet r=p.executeQuery()){return r.next();}}}
    private void insertMessage(Connection c,long id,String sender,String content)throws SQLException{try(PreparedStatement p=c.prepareStatement("INSERT INTO chatbot_messages(conversation_id,sender,message_content) VALUES(?,?,?)")){p.setLong(1,id);p.setString(2,sender);p.setString(3,content);p.executeUpdate();}}
    private String chatAnswer(Connection c,long uid,String q)throws SQLException{List<Map<String,Object>> a=rows(c,"SELECT analysis_id,quality_score,missing_values,invalid_values,duplicate_records,statistical_anomalies FROM analysis_results WHERE user_id=? ORDER BY analysis_id DESC LIMIT 1",uid);if(a.isEmpty())return "I cannot see an analysis for your account yet. Upload a CSV dataset and run an analysis first. I can then explain its quality score, missing values, invalid values, duplicates and detected anomalies.";Map<?,?> x=a.get(0);String l=q.toLowerCase(Locale.ROOT);if(l.contains("quality")||l.contains("score"))return "Your latest analysis (#"+x.get("analysis_id")+") has a data quality score of "+x.get("quality_score")+"%.";if(l.contains("missing"))return "Your latest analysis found "+x.get("missing_values")+" missing values.";if(l.contains("duplicate"))return "Your latest analysis found "+x.get("duplicate_records")+" duplicate records.";if(l.contains("anomal"))return "Your latest analysis found "+x.get("statistical_anomalies")+" statistical anomalies.";return "Latest analysis #"+x.get("analysis_id")+": quality "+x.get("quality_score")+"%, missing values "+x.get("missing_values")+", invalid values "+x.get("invalid_values")+", duplicate records "+x.get("duplicate_records")+", statistical anomalies "+x.get("statistical_anomalies")+". Ask me about quality, missing values, duplicates or anomalies.";}
    private long logNotification(long uid,String channel,String to,String subject,String message,String status,String provider,String ref,String error){try(Connection c=DatabaseConnection.getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO notification_logs(user_id,channel,recipient,subject,message_content,delivery_status,provider,provider_reference,error_message,sent_at) VALUES(?,?,?,?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){p.setLong(1,uid);p.setString(2,channel);p.setString(3,to);p.setString(4,subject);p.setString(5,message);p.setString(6,status);p.setString(7,provider);p.setString(8,ref);p.setString(9,error);if(status.equals("SENT"))p.setTimestamp(10,Timestamp.from(Instant.now()));else p.setNull(10,Types.TIMESTAMP);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();return r.getLong(1);}}catch(SQLException e){throw new IllegalStateException("Notification log could not be saved.",e);}}
    private void audit(Connection c,long uid,String action,String type,String details)throws SQLException{try(PreparedStatement p=c.prepareStatement("INSERT INTO audit_logs(user_id,action,entity_type,details) VALUES(?,?,?,?)")){p.setLong(1,uid);p.setString(2,action);p.setString(3,type);p.setString(4,"{\"details\":\""+details.replace("\\","\\\\").replace("\"","\\\"")+"\"}");p.executeUpdate();}}
    private ResponseEntity<Map<String,String>> error(HttpStatus s,String message){return ResponseEntity.status(s).body(Map.of("error",message));}
    private String str(Map<String,Object>b,String k){return String.valueOf(b.getOrDefault(k,"")).trim();}
    private long number(Object o,long d){try{return Long.parseLong(String.valueOf(o));}catch(Exception e){return d;}}
    private double decimal(Object o,double d){try{return Double.parseDouble(String.valueOf(o));}catch(Exception e){return d;}}
    private String enc(String s){return URLEncoder.encode(s,StandardCharsets.UTF_8);}
    private String csv(String s){return "\""+s.replace("\"","\"\"")+"\"";}
    private String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
    private boolean verifyStripe(String body,String header,String secret){try{String t=null,v1=null;for(String part:header.split(",")){String[]kv=part.split("=",2);if(kv.length==2){if(kv[0].equals("t"))t=kv[1];if(kv[0].equals("v1"))v1=kv[1];}}if(t==null||v1==null||Math.abs(Instant.now().getEpochSecond()-Long.parseLong(t))>300)return false;Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));byte[] h=mac.doFinal((t+"."+body).getBytes(StandardCharsets.UTF_8));StringBuilder hex=new StringBuilder();for(byte b:h)hex.append(String.format("%02x",b));return java.security.MessageDigest.isEqual(hex.toString().getBytes(StandardCharsets.UTF_8),v1.getBytes(StandardCharsets.UTF_8));}catch(Exception e){return false;}}
    /** Minimal one-page PDF writer for a plain-text analysis summary. */
    private byte[] simplePdf(String text){try{String[] lines=text.split("\\n");StringBuilder stream=new StringBuilder("BT /F1 10 Tf 50 780 Td 14 TL ");for(String line:lines){String safe=line.replace("\\","\\\\").replace("(","\\(").replace(")","\\)");stream.append("(").append(safe).append(") Tj T* ");}stream.append("ET");String content=stream.toString();List<String> objs=List.of("<< /Type /Catalog /Pages 2 0 R >>","<< /Type /Pages /Kids [3 0 R] /Count 1 >>","<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>","<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>","<< /Length "+content.getBytes(StandardCharsets.US_ASCII).length+" >>\nstream\n"+content+"\nendstream");StringBuilder pdf=new StringBuilder("%PDF-1.4\n");List<Integer> offsets=new ArrayList<>();for(int i=0;i<objs.size();i++){offsets.add(pdf.toString().getBytes(StandardCharsets.US_ASCII).length);pdf.append(i+1).append(" 0 obj\n").append(objs.get(i)).append("\nendobj\n");}int xref=pdf.toString().getBytes(StandardCharsets.US_ASCII).length;pdf.append("xref\n0 6\n0000000000 65535 f \n");for(int off:offsets)pdf.append(String.format("%010d 00000 n \n",off));pdf.append("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF");return pdf.toString().getBytes(StandardCharsets.US_ASCII);}catch(Exception e){throw new IllegalStateException(e);}}
}
