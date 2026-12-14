import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";
const url=Deno.env.get("SUPABASE_URL")!;const serviceKey=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;const paystackKey=Deno.env.get("PAYSTACK_SECRET_KEY")||Deno.env.get("PAYSTACK_SECRET")||"";const db=createClient(url,serviceKey,{auth:{autoRefreshToken:false,persistSession:false}});const json=(body:unknown,status=200)=>new Response(JSON.stringify(body),{status,headers:{"content-type":"application/json"}});
async function hmacSha512(secret:string,body:string){const key=await crypto.subtle.importKey("raw",new TextEncoder().encode(secret),{name:"HMAC",hash:"SHA-512"},false,["sign"]);const sig=await crypto.subtle.sign("HMAC",key,new TextEncoder().encode(body));return Array.from(new Uint8Array(sig)).map(b=>b.toString(16).padStart(2,"0")).join("");}
async function paystackVerify(reference:string){const r=await fetch("https://api.paystack.co/transaction/verify/"+encodeURIComponent(reference),{headers:{Authorization:"Bearer "+paystackKey,"Content-Type":"application/json"}});const j=await r.json().catch(()=>({}));if(!r.ok||j.status===false)throw new Error(j.message||"PAYSTACK_VERIFY_FAILED");return j.data||{};}
Deno.serve(async req=>{try{if(req.method!=="POST")return json({error:"POST_REQUIRED"},405);if(!paystackKey||!serviceKey)return json({error:"PAYMENT_NOT_CONFIGURED"},503);const raw=await req.text(),signature=(req.headers.get("x-paystack-signature")||"").trim().toLowerCase();if(!signature)return json({error:"SIGNATURE_REQUIRED"},401);const expected=await hmacSha512(paystackKey,raw);if(signature.length!==expected.length)return json({error:"INVALID_SIGNATURE"},401);let diff=0;for(let i=0;i<expected.length;i++)diff|=signature.charCodeAt(i)^expected.charCodeAt(i);if(diff!==0)return json({error:"INVALID_SIGNATURE"},401);const event=JSON.parse(raw);if(event?.event!=="charge.success")return json({ok:true,ignored:true});const data=event?.data||{},reference=String(data.reference||"").trim(),transactionId=String(data.id||"").trim();if(!reference||!transactionId)return json({error:"PAYMENT_IDENTIFIERS_REQUIRED"},400);
 // Donations are handled directly by Paystack and do not grant membership entitlements.
 if(reference.startsWith("GR-DON-"))return json({ok:true,donation:true});
 // NeaRer Rooms uses its own ledger and idempotent fulfilment RPC. Keep this
 // branch ahead of the original GiftRush subscription flow; existing plans
 // continue through the unchanged code below.
 const {data:roomTx,error:roomTxError}=await db.from("nearer_room_payments").select("*").eq("reference",reference).maybeSingle();
 if(roomTxError)throw roomTxError;
 if(roomTx){
  if(roomTx.payment_status==="SUCCESS"){
   if(String(roomTx.provider_transaction_id||"")===transactionId)return json({ok:true,nearer_rooms:true,already_processed:true});
   return json({error:"ROOM_PAYMENT_ALREADY_PROCESSED"},409);
  }
  const roomVerified=await paystackVerify(reference);
  if(roomVerified.status!=="success")return json({error:"ROOM_PAYMENT_NOT_SUCCESSFUL"},402);
  const roomAmount=Number(roomVerified.amount||0)/100;
  const roomCurrency=String(roomVerified.currency||"").toUpperCase();
  if(Math.abs(roomAmount-Number(roomTx.amount))>0.001||roomCurrency!==String(roomTx.currency).toUpperCase())return json({error:"ROOM_PAYMENT_AMOUNT_MISMATCH"},409);
  if(String(roomVerified.id||"")!==transactionId)return json({error:"ROOM_TRANSACTION_ID_MISMATCH"},409);
  if(roomVerified.metadata?.user_id&&String(roomVerified.metadata.user_id)!==String(roomTx.user_id))return json({error:"ROOM_PAYMENT_USER_MISMATCH"},409);
  if(roomVerified.metadata?.payment_id&&String(roomVerified.metadata.payment_id)!==String(roomTx.id))return json({error:"ROOM_PAYMENT_METADATA_MISMATCH"},409);
  if(roomVerified.metadata?.product_key&&String(roomVerified.metadata.product_key)!==String(roomTx.metadata?.product_key||""))return json({error:"ROOM_PAYMENT_PRODUCT_MISMATCH"},409);
  const {data:roomDone,error:roomDoneError}=await db.rpc("complete_nearer_room_payment",{
   p_reference:reference,p_user_id:roomTx.user_id,p_provider_transaction_id:transactionId,
   p_amount:roomAmount,p_currency:roomCurrency,
   p_metadata:{channel:String(roomVerified.channel||"PAYSTACK"),status:"success",webhook_event:"charge.success"}
  });
  if(roomDoneError){
   if(String(roomDoneError.message||"").includes("duplicate key")||String(roomDoneError.message||"").includes("ROOM_PAYMENT_ALREADY_PROCESSED"))return json({ok:true,nearer_rooms:true,already_processed:true});
   throw roomDoneError;
  }
  return json({ok:true,nearer_rooms:true,verified:true,reference,result:roomDone});
 }
 const {data:tx,error:te}=await db.from("payment_transactions").select("*").eq("reference",reference).maybeSingle();if(te)throw te;if(!tx)return json({error:"PAYMENT_REFERENCE_NOT_FOUND"},404);if(tx.status==="SUCCESS"){if(String(tx.paystack_transaction_id||"")===transactionId)return json({ok:true,already_processed:true});return json({error:"PAYMENT_ALREADY_PROCESSED"},409);}const verified=await paystackVerify(reference);if(verified.status!=="success")return json({error:"PAYMENT_NOT_SUCCESSFUL"},402);const amount=Number(verified.amount||0)/100,currency=String(verified.currency||"").toUpperCase();if(Math.abs(amount-Number(tx.amount))>0.001||currency!==String(tx.currency).toUpperCase())return json({error:"PAYMENT_AMOUNT_MISMATCH"},409);if(String(verified.id||"")!==transactionId)return json({error:"TRANSACTION_ID_MISMATCH"},409);if(verified.metadata?.user_id&&String(verified.metadata.user_id)!==String(tx.user_id))return json({error:"PAYMENT_METADATA_USER_MISMATCH"},409);if(verified.metadata?.plan_key&&String(verified.metadata.plan_key).toUpperCase()!==String(tx.plan_key).toUpperCase())return json({error:"PAYMENT_METADATA_PLAN_MISMATCH"},409);const {data:done,error:de}=await db.rpc("complete_giftrush_payment",{p_reference:reference,p_user_id:tx.user_id,p_plan_key:tx.plan_key,p_amount:tx.amount,p_currency:tx.currency,p_payment_method:String(verified.channel||"PAYSTACK"),p_paystack_status:"success",p_paystack_transaction_id:transactionId,p_metadata:verified});if(de){if(String(de.message||"").includes("duplicate key")||String(de.message||"").includes("PAYMENT_ALREADY_PROCESSED"))return json({ok:true,already_processed:true});throw de;}return json({ok:true,verified:true,reference,plan_key:tx.plan_key,result:done});}catch(e){console.error(e);return json({error:e instanceof Error?e.message:"WEBHOOK_ERROR"},500);}});
