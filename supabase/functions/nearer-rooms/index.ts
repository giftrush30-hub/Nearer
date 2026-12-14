import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";
import { canCreateMemberRoom, getRoomCreationAllowance, isRoomLocationLevelValid, isValidRoomName } from "./room-creation-policy.ts";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const PAYSTACK_SECRET = Deno.env.get("PAYSTACK_SECRET_KEY") || Deno.env.get("PAYSTACK_SECRET") || "";
const VERIFY_BUCKET = "nearer-room-verification";
const db = createClient(SUPABASE_URL, SERVICE_ROLE_KEY, { auth: { autoRefreshToken: false, persistSession: false } });

const headers = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
  "access-control-allow-origin": "*",
  "access-control-allow-headers": "authorization, apikey, content-type, x-client-info",
  "access-control-allow-methods": "GET, POST, OPTIONS"
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers });
const categories = new Set([
  "Education","Business","Sports","Entertainment","Movies","Music","Lifestyle","Everyday Life",
  "Technology","Gaming","Faith & Spirituality","Health & Wellness","Travel","Parenting",
  "Relationships","Careers & Jobs","Community Help","Politics & Society",
  "Food & Culture","Language & Culture","School & Campus","Local Communities"
]);
const organisationTypes = new Set(["CHURCH","BRAND","SCHOOL","UNIVERSITY","BUSINESS","NGO","INSTITUTION","OTHER"]);
const scopes = new Set(["NEIGHBOURHOOD","LOCAL_GOVERNMENT","CITY","STATE","COUNTRY","INTERNATIONAL","GLOBAL"]);

function slugify(value: string) {
  const base = value.normalize("NFKD").toLowerCase().replace(/[\u0300-\u036f]/g, "")
    .replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "").slice(0, 52);
  return base || "community";
}
function cleanText(value: unknown, max: number) {
  return String(value ?? "").trim().slice(0, max);
}
function bearer(req: Request) {
  return (req.headers.get("authorization") || "").replace(/^Bearer\s+/i, "").trim();
}
async function requireUser(req: Request) {
  const token = bearer(req);
  if (!token) throw Object.assign(new Error("AUTH_REQUIRED"), { status: 401 });
  const { data, error } = await db.auth.getUser(token);
  if (error || !data.user) throw Object.assign(new Error("INVALID_AUTH"), { status: 401 });
  return data.user;
}
async function roomMembership(roomId: string, userId: string) {
  const { data, error } = await db.from("nearer_room_memberships")
    .select("id,role,member_status").eq("room_id", roomId).eq("user_id", userId).maybeSingle();
  if (error) throw error;
  return data;
}
async function requireFounder(userId: string) {
  const { data:founder,error } = await db.from("users")
    .select("id,is_verified_founder,account_status,is_suspended,full_name,username")
    .eq("id",userId).maybeSingle();
  if (error) throw error;
  if (!founder?.is_verified_founder || founder.account_status!=="ACTIVE" || founder.is_suspended) {
    throw Object.assign(new Error("FOUNDER_ACCESS_REQUIRED"),{status:403});
  }
  return founder;
}
async function requireRoomAdmin(roomId: string, userId: string, moderatorsAllowed = false) {
  const membership = await roomMembership(roomId, userId);
  const allowed = moderatorsAllowed ? ["OWNER","ADMIN","MODERATOR"] : ["OWNER","ADMIN"];
  if (!membership || membership.member_status !== "ACTIVE" || !allowed.includes(membership.role)) {
    throw Object.assign(new Error("ROOM_ADMIN_REQUIRED"), { status: 403 });
  }
  if (membership.role === "ADMIN") {
    const entitlements = await activeEntitlement(userId);
    if (!entitlements.some((x:any) => x.premium_admin)) {
      throw Object.assign(new Error("PREMIUM_ADMIN_PLAN_REQUIRED"), { status: 402 });
    }
  }
  return membership;
}
async function requireActiveRoom(roomId: string) {
  const { data, error } = await db.from("nearer_rooms")
    .select("id,slug,name,room_kind,status,is_public,owner_user_id,category")
    .eq("id", roomId).eq("status", "ACTIVE").eq("is_public", true).maybeSingle();
  if (error) throw error;
  if (!data) throw Object.assign(new Error("ROOM_NOT_FOUND"), { status: 404 });
  return data;
}
async function activeEntitlement(userId: string) {
  const { data, error } = await db.from("nearer_room_entitlements")
    .select("product_key,status,ends_at,room_creation_active,max_rooms,premium_admin,multi_room,promotion_credits")
    .eq("user_id", userId).eq("status", "ACTIVE");
  if (error) throw error;
  const now = Date.now();
  return (data || []).filter((x: any) => !x.ends_at || Date.parse(x.ends_at) > now);
}
async function listProducts() {
  const { data, error } = await db.from("nearer_room_products")
    .select("product_key,purpose,title,description,amount,currency,duration_days,max_rooms,premium_admin,multi_room,promotion_credits,stars_amount")
    .eq("active", true).gt("amount", 0).order("amount", { ascending: true });
  if (error) throw error;
  return data || [];
}
async function descendantLocationIds(locationId: string) {
  // Include the selected place, its immediate child places and its ancestor chain.
  // This keeps a country result to its states rather than dumping every LGA at once.
  const ids = [locationId];
  const { data:children,error:childrenError } = await db.from("nearer_room_locations")
    .select("id").eq("parent_id",locationId).eq("is_active",true).limit(300);
  if (childrenError) throw childrenError;
  ids.push(...(children || []).map((x:any)=>x.id));
  let currentId = locationId;
  for (let depth=0; depth<6; depth++) {
    const { data:current,error } = await db.from("nearer_room_locations")
      .select("parent_id").eq("id",currentId).maybeSingle();
    if (error) throw error;
    if (!current?.parent_id) break;
    ids.push(current.parent_id);
    currentId = current.parent_id;
  }
  return [...new Set(ids)];
}
async function ensureVerificationBucket() {
  const { data, error } = await db.storage.listBuckets();
  if (error) throw error;
  if ((data || []).some((b: any) => b.name === VERIFY_BUCKET)) return;
  const created = await db.storage.createBucket(VERIFY_BUCKET, {
    public: false,
    fileSizeLimit: 10 * 1024 * 1024,
    allowedMimeTypes: ["application/pdf","image/jpeg","image/png"]
  });
  if (created.error && !String(created.error.message || "").toLowerCase().includes("already")) throw created.error;
}
async function paystack(path: string, body?: unknown) {
  if (!PAYSTACK_SECRET) throw Object.assign(new Error("PAYSTACK_NOT_CONFIGURED"), { status: 503 });
  const response = await fetch("https://api.paystack.co" + path, {
    method: body ? "POST" : "GET",
    headers: { authorization: "Bearer " + PAYSTACK_SECRET, "content-type": "application/json" },
    body: body ? JSON.stringify(body) : undefined
  });
  const result = await response.json().catch(() => ({}));
  if (!response.ok || result.status === false) throw new Error(result.message || "PAYSTACK_ERROR");
  return result;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers });
  try {
    const user = await requireUser(req);
    const url = new URL(req.url);

    if (req.method === "GET") {
      const action = url.searchParams.get("action") || "directory";
      if (action === "founder_access") {
        const { data:founder,error } = await db.from("users")
          .select("id,is_verified_founder,account_status,is_suspended").eq("id",user.id).maybeSingle();
        if (error) throw error;
        return json({ is_founder:!!founder?.is_verified_founder && founder.account_status==="ACTIVE" && !founder.is_suspended });
      }
      if (action === "my_organisations") {
        const { data:privateRows,error:privateError } = await db.from("nearer_room_organisation_private")
          .select("organisation_id,legal_name,registration_payment_status,reviewed_at,review_note_private")
          .eq("owner_user_id",user.id).limit(50);
        if (privateError) throw privateError;
        const ids=(privateRows||[]).map((x:any)=>x.organisation_id);
        if (!ids.length) return json({ organisations:[] });
        const [{data:orgs,error:orgError},{data:docs,error:docsError}] = await Promise.all([
          db.from("nearer_room_organisations").select("id,organisation_type,public_name,slug,country,state_or_region,city,verification_status,verified_at,created_at,metadata").in("id",ids),
          db.from("nearer_room_verification_documents").select("id,organisation_id,document_type,review_status,created_at").in("organisation_id",ids).order("created_at",{ascending:false})
        ]);
        if (orgError) throw orgError;
        if (docsError) throw docsError;
        const privates=new Map((privateRows||[]).map((x:any)=>[x.organisation_id,x]));
        const grouped=new Map<string,any[]>();
        for (const doc of docs||[]) grouped.set(doc.organisation_id,[...(grouped.get(doc.organisation_id)||[]),doc]);
        return json({ organisations:(orgs||[]).map((org:any)=>({...org,legal_name:privates.get(org.id)?.legal_name,registration_payment_status:privates.get(org.id)?.registration_payment_status,review_note_private:privates.get(org.id)?.review_note_private,documents:grouped.get(org.id)||[]})) });
      }
      if (action === "admin_pending_organisations") {
        await requireFounder(user.id);
        const { data:orgs,error:orgError } = await db.from("nearer_room_organisations")
          .select("id,organisation_type,public_name,slug,country,state_or_region,city,website_url,verification_status,created_at")
          .in("verification_status",["PENDING","REJECTED"]).order("created_at").limit(50);
        if (orgError) throw orgError;
        const ids=(orgs||[]).map((x:any)=>x.id);
        if (!ids.length) return json({ organisations:[] });
        const [{data:privateRows,error:privateError},{data:docs,error:docsError}] = await Promise.all([
          db.from("nearer_room_organisation_private").select("organisation_id,owner_user_id,legal_name,registration_payment_status,private_contact_email").in("organisation_id",ids),
          db.from("nearer_room_verification_documents").select("id,organisation_id,document_type,review_status,created_at,private_object_path").in("organisation_id",ids).order("created_at",{ascending:false})
        ]);
        if (privateError) throw privateError;
        if (docsError) throw docsError;
        const owners=[...new Set((privateRows||[]).map((x:any)=>x.owner_user_id))];
        const {data:ownerProfiles,error:ownerError}=await db.from("users").select("id,full_name,username,profile_photo_url").in("id",owners);
        if (ownerError) throw ownerError;
        const privates=new Map((privateRows||[]).map((x:any)=>[x.organisation_id,x]));
        const profiles=new Map((ownerProfiles||[]).map((x:any)=>[x.id,x]));
        const docsWithUrls=await Promise.all((docs||[]).map(async (doc:any)=>{
          const {data:signed}=await db.storage.from(VERIFY_BUCKET).createSignedUrl(doc.private_object_path,600);
          return {id:doc.id,organisation_id:doc.organisation_id,document_type:doc.document_type,review_status:doc.review_status,created_at:doc.created_at,review_url:signed?.signedUrl||null};
        }));
        const grouped=new Map<string,any[]>();
        for(const doc of docsWithUrls) grouped.set(doc.organisation_id,[...(grouped.get(doc.organisation_id)||[]),doc]);
        return json({ organisations:(orgs||[]).map((org:any)=>{
          const priv=privates.get(org.id);
          return {...org,owner:profiles.get(priv?.owner_user_id),legal_name:priv?.legal_name,registration_payment_status:priv?.registration_payment_status,private_contact_email:priv?.private_contact_email,documents:grouped.get(org.id)||[]};
        }) });
      }
      if (action === "directory") {
        const search = cleanText(url.searchParams.get("q"), 80);
        const category = cleanText(url.searchParams.get("category"), 80);
        const locationId = cleanText(url.searchParams.get("location_id"), 64);
        let query = db.from("nearer_rooms")
          .select("id,slug,name,description,category,room_kind,audience_scope,location_id,member_count,created_at")
          .eq("status","ACTIVE").eq("is_public",true)
          .order("member_count",{ascending:false}).order("name",{ascending:true}).limit(60);
        if (!locationId) query = query.neq("room_kind","LOCATION");
        if (search) query = query.ilike("name", "%" + search.replace(/[%_]/g, "") + "%");
        if (category && categories.has(category)) query = query.eq("category", category);
        if (locationId) {
          const descendants = await descendantLocationIds(locationId);
          query = query.in("location_id", descendants);
        }
        const { data, error } = await query;
        if (error) throw error;
        return json({ rooms: data || [] });
      }
      if (action === "locations") {
        const parentId = cleanText(url.searchParams.get("parent_id"),64);
        const level = cleanText(url.searchParams.get("level"),32);
        let query = db.from("nearer_room_locations")
          .select("id,parent_id,level,name,slug,country_code")
          .eq("is_active",true).order("name").limit(300);
        if (parentId) query = query.eq("parent_id",parentId);
        else if (level) query = query.eq("level",level);
        const { data,error } = await query;
        if (error) throw error;
        return json({ locations:data || [] });
      }
      if (action === "location_search") {
        const search = cleanText(url.searchParams.get("q"),80);
        if (search.length < 2) return json({ locations:[] });
        const { data,error } = await db.from("nearer_room_locations")
          .select("id,parent_id,level,name,slug,country_code")
          .eq("is_active",true).ilike("name","%"+search.replace(/[%_]/g,"")+"%")
          .order("level").order("name").limit(40);
        if (error) throw error;
        return json({ locations:data || [] });
      }
      if (action === "organisations") {
        const type = cleanText(url.searchParams.get("type"),32);
        let query = db.from("nearer_room_organisations")
          .select("id,organisation_type,public_name,slug,country,state_or_region,city,website_url,verification_status,verified_at")
          .eq("verification_status","APPROVED").order("public_name").limit(80);
        if (type && organisationTypes.has(type)) query = query.eq("organisation_type",type);
        const { data,error } = await query;
        if (error) throw error;
        return json({ organisations:data || [] });
      }
      if (action === "live") {
        const { data,error } = await db.from("nearer_room_live_sessions")
          .select("id,room_id,mode,status,audience_count,scheduled_at,started_at,ended_at,room:nearer_rooms!inner(status,is_public)")
          .eq("status","LIVE").eq("room.status","ACTIVE").eq("room.is_public",true)
          .order("started_at",{ascending:false}).limit(50);
        if (error) throw error;
        return json({ sessions:(data || []).map(({room,...session}:any)=>session) });
      }
      if (action === "my_rooms") {
        const { data:memberships,error:membershipError } = await db.from("nearer_room_memberships")
          .select("room_id,role,member_status").eq("user_id",user.id)
          .in("role",["OWNER","ADMIN","MODERATOR"]).in("member_status",["ACTIVE","MUTED"]).limit(150);
        if (membershipError) throw membershipError;
        const roomIds = [...new Set((memberships || []).map((x:any)=>x.room_id))];
        if (roomIds.length===0) return json({ rooms:[] });
        const { data,error } = await db.from("nearer_rooms")
          .select("id,slug,name,description,category,room_kind,status,audience_scope,member_count,created_at,owner_user_id")
          .in("id",roomIds).order("created_at",{ascending:false}).limit(100);
        if (error) throw error;
        const roles = new Map((memberships || []).map((x:any)=>[x.room_id,x.role]));
        return json({ rooms:(data || []).map((room:any)=>({...room,my_role:roles.get(room.id)||"MEMBER"})) });
      }
      if (action === "my_entitlements") return json({ entitlements:await activeEntitlement(user.id) });
      if (action === "products") return json({ products:await listProducts() });
      if (action === "messages") {
        const roomId = cleanText(url.searchParams.get("room_id"),64);
        if (!roomId) return json({ error:"ROOM_ID_REQUIRED" },400);
        await requireActiveRoom(roomId);
        const membership = await roomMembership(roomId,user.id);
        if (!membership || !["ACTIVE","MUTED"].includes(membership.member_status)) return json({ error:"ROOM_MEMBERSHIP_REQUIRED" },403);
        const { data,error } = await db.from("nearer_room_messages")
          .select("id,room_id,sender_user_id,message_type,body,attachment_metadata,reply_to_message_id,is_pinned,created_at")
          .eq("room_id",roomId).is("deleted_at",null).order("created_at",{ascending:false}).limit(60);
        if (error) throw error;
        return json({ messages:(data || []).reverse() });
      }
      if (action === "events") {
        const roomId = cleanText(url.searchParams.get("room_id"),64);
        let query = db.from("nearer_room_events")
          .select("id,room_id,title,description,event_type,status,starts_at,ends_at,replay_url,is_ticketed,ticket_price,currency,room:nearer_rooms!inner(status,is_public)")
          .eq("status","PUBLISHED").eq("room.status","ACTIVE").eq("room.is_public",true)
          .order("starts_at").limit(60);
        if (roomId) query = query.eq("room_id",roomId);
        const { data,error } = await query;
        if (error) throw error;
        return json({ events:(data || []).map(({room,...event}:any)=>event) });
      }
      if (action === "opportunities") {
        const { data,error } = await db.from("nearer_room_opportunities")
          .select("id,room_id,title,description,opportunity_type,location_id,application_url,expires_at,verified_source,created_at,room:nearer_rooms!inner(status,is_public)")
          .eq("status","PUBLISHED").eq("room.status","ACTIVE").eq("room.is_public",true)
          .order("created_at",{ascending:false}).limit(60);
        if (error) throw error;
        return json({ opportunities:(data || []).map(({room,...opportunity}:any)=>opportunity) });
      }
      return json({ error:"UNKNOWN_ACTION" },400);
    }

    if (req.method !== "POST") return json({ error:"METHOD_NOT_ALLOWED" },405);
    const body = await req.json().catch(() => ({}));
    const action = String(body.action || "").toLowerCase();

    if (action === "admin_review_document") {
      await requireFounder(user.id);
      const documentId=cleanText(body.document_id,64);
      const decision=cleanText(body.decision,16).toUpperCase();
      const note=cleanText(body.private_note,1000);
      if (!documentId || !["APPROVE","REJECT"].includes(decision)) return json({ error:"INVALID_DOCUMENT_REVIEW" },400);
      const {data,error}=await db.rpc("review_nearer_room_document",{
        p_document_id:documentId,p_reviewer_id:user.id,p_decision:decision,p_private_note:note||null
      });
      if (error) throw error;
      return json(data);
    }
    if (action === "admin_review_organisation") {
      await requireFounder(user.id);
      const organisationId=cleanText(body.organisation_id,64);
      const decision=cleanText(body.decision,16).toUpperCase();
      const note=cleanText(body.private_note,1000);
      if (!organisationId || !["APPROVE","REJECT"].includes(decision)) return json({ error:"INVALID_ORGANISATION_REVIEW" },400);
      const {data,error}=await db.rpc("review_nearer_room_organisation",{
        p_organisation_id:organisationId,p_reviewer_id:user.id,p_decision:decision,p_private_note:note||null
      });
      if (error) throw error;
      return json(data);
    }
    if (action === "create_room") {
      const name = cleanText(body.name,48).replace(/\\s+/g," ");
      const description = cleanText(body.description,500);
      const category = cleanText(body.category,80);
      const audienceScope = cleanText(body.audience_scope,32).toUpperCase() || "GLOBAL";
      const locationId = cleanText(body.location_id,64) || null;
      if (!isValidRoomName(name)) {
        return json({ error:"INVALID_ROOM_NAME",message:"Room names must contain 3–48 letters or numbers." },400);
      }
      if (category && !categories.has(category)) return json({ error:"INVALID_ROOM_CATEGORY" },400);
      if (!scopes.has(audienceScope)) return json({ error:"INVALID_AUDIENCE_SCOPE" },400);
      const localScopes = ["NEIGHBOURHOOD","LOCAL_GOVERNMENT","CITY","STATE","COUNTRY"];
      if (localScopes.includes(audienceScope) && !locationId) return json({ error:"ROOM_LOCATION_REQUIRED" },400);
      if (locationId) {
        const { data:location,error:locationError } = await db.from("nearer_room_locations")
          .select("id,level,is_active").eq("id",locationId).maybeSingle();
        if (locationError) throw locationError;
        if (!location?.is_active) return json({ error:"ROOM_LOCATION_NOT_FOUND" },404);
        if (!isRoomLocationLevelValid(audienceScope,location.level)) {
          return json({ error:"ROOM_LOCATION_SCOPE_MISMATCH",message:"Choose a location that matches the selected audience level." },400);
        }
      }

      const entitlements = await activeEntitlement(user.id);
      const allowance = getRoomCreationAllowance(entitlements);
      const creationPlans = allowance.active;
      if (!creationPlans.length) return json({ error:"ROOM_CREATION_ENTITLEMENT_REQUIRED",message:"Purchase a Room Creator plan before creating a public room." },402);
      const { count:ownedCount,error:countError } = await db.from("nearer_rooms")
        .select("id",{count:"exact",head:true}).eq("owner_user_id",user.id)
        .eq("room_kind","MEMBER_CREATED");
      if (countError) throw countError;
      const ownedRoomCount = ownedCount || 0;
      const allowedRooms = allowance.maxRooms;
      if (!canCreateMemberRoom(entitlements,ownedRoomCount)) {
        return json({ error:allowance.multiRoomEnabled?"MULTI_ROOM_LIMIT_REACHED":"MULTI_ROOM_LICENSE_REQUIRED",message:"Your current room-creation plan has reached its room limit. Upgrade to a multi-room plan to create more." },402);
      }

      const baseSlug = slugify(name);
      const slug = baseSlug+"-"+crypto.randomUUID().replaceAll("-","").slice(0,8);
      const { data:room,error:roomError } = await db.from("nearer_rooms").insert({
        slug,name,description,category:category||"Local Communities",room_kind:"MEMBER_CREATED",
        status:"ACTIVE",is_public:true,audience_scope:audienceScope,owner_user_id:user.id,
        location_id:locationId,metadata:{created_via:"member_room_creator",creation_entitlement_product_keys:creationPlans.map((x:any)=>x.product_key)}
      }).select("id,slug,name,description,category,room_kind,status,audience_scope,location_id,member_count,created_at,owner_user_id").single();
      if (roomError) throw roomError;
      const { error:membershipError } = await db.from("nearer_room_memberships").insert({
        room_id:room.id,user_id:user.id,role:"OWNER",member_status:"ACTIVE"
      });
      if (membershipError) {
        await db.from("nearer_rooms").delete().eq("id",room.id).eq("owner_user_id",user.id);
        throw membershipError;
      }
      return json({ ok:true,room,rooms_remaining:Math.max(0,allowedRooms-(ownedCount||0)-1) },201);
    }

    if (action === "join_room") {
      const roomId = cleanText(body.room_id,64);
      if (!roomId) return json({ error:"ROOM_ID_REQUIRED" },400);
      await requireActiveRoom(roomId);
      const existing = await roomMembership(roomId,user.id);
      if (existing?.member_status === "BANNED") return json({ error:"ROOM_ACCESS_RESTRICTED" },403);
      if (existing?.member_status === "ACTIVE" || existing?.member_status === "MUTED") {
        return json({ ok:true,already_joined:true,role:existing.role });
      }
      if (existing) {
        const { error } = await db.from("nearer_room_memberships")
          .update({ member_status:"ACTIVE",joined_at:new Date().toISOString() })
          .eq("id",existing.id);
        if (error) throw error;
      } else {
        const { error } = await db.from("nearer_room_memberships").insert({ room_id:roomId,user_id:user.id,role:"MEMBER",member_status:"ACTIVE" });
        if (error) throw error;
      }
      return json({ ok:true,joined:true });
    }

    if (action === "leave_room") {
      const roomId = cleanText(body.room_id,64);
      const membership = await roomMembership(roomId,user.id);
      if (!membership || membership.member_status === "LEFT") return json({ ok:true,left:true });
      if (membership.role === "OWNER") return json({ error:"TRANSFER_OWNERSHIP_BEFORE_LEAVING" },409);
      const { error } = await db.from("nearer_room_memberships").update({ member_status:"LEFT" }).eq("id",membership.id);
      if (error) throw error;
      return json({ ok:true,left:true });
    }

    if (action === "send_message") {
      const roomId = cleanText(body.room_id,64);
      const message = cleanText(body.body,10000);
      const messageType = cleanText(body.message_type,20) || "TEXT";
      if (!roomId || !message || messageType !== "TEXT") return json({ error:"INVALID_MESSAGE" },400);
      await requireActiveRoom(roomId);
      const membership = await roomMembership(roomId,user.id);
      if (!membership || !["ACTIVE","MUTED"].includes(membership.member_status)) return json({ error:"ROOM_MEMBERSHIP_REQUIRED" },403);
      const since = new Date(Date.now()-10000).toISOString();
      const { count,error:rateError } = await db.from("nearer_room_messages")
        .select("id",{count:"exact",head:true}).eq("room_id",roomId).eq("sender_user_id",user.id).gte("created_at",since);
      if (rateError) throw rateError;
      if ((count || 0) >= 8) return json({ error:"MESSAGE_RATE_LIMIT" },429);
      const { data,error } = await db.from("nearer_room_messages")
        .insert({ room_id:roomId,sender_user_id:user.id,message_type:"TEXT",body:message })
        .select("id,room_id,sender_user_id,message_type,body,created_at").single();
      if (error) throw error;
      return json({ ok:true,message:data },201);
    }

    if (action === "report") {
      const roomId = cleanText(body.room_id,64);
      const reason = cleanText(body.reason,80);
      const details = cleanText(body.details,4000);
      if (!roomId || !reason) return json({ error:"REPORT_DETAILS_REQUIRED" },400);
      await requireActiveRoom(roomId);
      const { data,error } = await db.from("nearer_room_reports").insert({
        room_id:roomId,reporter_user_id:user.id,
        target_user_id:cleanText(body.target_user_id,64)||null,
        target_message_id:cleanText(body.target_message_id,64)||null,
        reason,details
      }).select("id,status,created_at").single();
      if (error) throw error;
      return json({ ok:true,report:data },201);
    }

    if (action === "apply_organisation") {
      const type = cleanText(body.organisation_type,32).toUpperCase();
      const publicName = cleanText(body.public_name,120);
      const legalName = cleanText(body.legal_name,180);
      const country = cleanText(body.country,80);
      if (!organisationTypes.has(type) || publicName.length<2 || legalName.length<2 || !country) {
        return json({ error:"ORGANISATION_APPLICATION_INCOMPLETE" },400);
      }
      const slug = slugify(publicName);
      const { data:existing } = await db.from("nearer_room_organisations").select("id").eq("slug",slug).maybeSingle();
      if (existing) return json({ error:"ORGANISATION_NAME_ALREADY_REGISTERED" },409);
      const { data:org,error:orgError } = await db.from("nearer_room_organisations").insert({
        organisation_type:type,public_name:publicName,slug,country,
        state_or_region:cleanText(body.state_or_region,80)||null,
        city:cleanText(body.city,80)||null,
        website_url:cleanText(body.website_url,300)||null,
        verification_status:"PENDING"
      }).select("id,organisation_type,public_name,slug,verification_status,created_at").single();
      if (orgError) throw orgError;
      const { error:privateError } = await db.from("nearer_room_organisation_private").insert({
        organisation_id:org.id,owner_user_id:user.id,legal_name:legalName,
        registration_payment_status:"UNPAID",
        private_contact_email:cleanText(body.private_contact_email,254)||user.email||null
      });
      if (privateError) {
        await db.from("nearer_room_organisations").delete().eq("id",org.id);
        throw privateError;
      }
      return json({ ok:true,application:org,next_step:"SUBMIT_VERIFICATION_DOCUMENTS" },201);
    }

    if (action === "create_verification_upload") {
      const organisationId = cleanText(body.organisation_id,64);
      const documentType = cleanText(body.document_type,60);
      const fileName = cleanText(body.file_name,120).replace(/[^A-Za-z0-9._-]/g,"_");
      const mime = cleanText(body.mime_type,80).toLowerCase();
      if (!organisationId || !documentType || !fileName || !["application/pdf","image/jpeg","image/png"].includes(mime)) {
        return json({ error:"INVALID_VERIFICATION_DOCUMENT" },400);
      }
      const { data:owned,error:ownerError } = await db.from("nearer_room_organisation_private")
        .select("organisation_id").eq("organisation_id",organisationId).eq("owner_user_id",user.id).maybeSingle();
      if (ownerError) throw ownerError;
      if (!owned) return json({ error:"ORGANISATION_OWNER_MISMATCH" },403);
      const {data:publicOrg,error:publicOrgError}=await db.from("nearer_room_organisations")
        .select("verification_status").eq("id",organisationId).maybeSingle();
      if (publicOrgError) throw publicOrgError;
      if (!publicOrg || publicOrg.verification_status==="APPROVED" || publicOrg.verification_status==="SUSPENDED") return json({ error:"ORGANISATION_DOCUMENTS_LOCKED" },409);
      const { count:documentCount,error:documentCountError } = await db.from("nearer_room_verification_documents")
        .select("id",{count:"exact",head:true}).eq("organisation_id",organisationId).eq("uploaded_by",user.id);
      if (documentCountError) throw documentCountError;
      if ((documentCount || 0) >= 10) return json({ error:"DOCUMENT_UPLOAD_LIMIT_REACHED" },409);
      await ensureVerificationBucket();
      const path = organisationId+"/"+user.id+"/"+crypto.randomUUID()+"_"+fileName;
      const { data:signed,error:signedError } = await db.storage.from(VERIFY_BUCKET).createSignedUploadUrl(path);
      if (signedError) throw signedError;
      const { data:doc,error:docError } = await db.from("nearer_room_verification_documents").insert({
        organisation_id:organisationId,uploaded_by:user.id,document_type:documentType,
        private_object_path:path,review_status:"PENDING"
      }).select("id,document_type,review_status,created_at").single();
      if (docError) throw docError;
      return json({ ok:true,document:doc,upload:{path:signed.path,token:signed.token,bucket:VERIFY_BUCKET} },201);
    }

    if (action === "confirm_verification_upload") {
      const documentId = cleanText(body.document_id,64);
      const { data:doc,error:docError } = await db.from("nearer_room_verification_documents")
        .select("id,organisation_id,private_object_path,review_status")
        .eq("id",documentId).eq("uploaded_by",user.id).maybeSingle();
      if (docError) throw docError;
      if (!doc) return json({ error:"DOCUMENT_NOT_FOUND" },404);
      const folder = doc.private_object_path.split("/").slice(0,-1).join("/");
      const fileName = doc.private_object_path.split("/").pop();
      const { data:objects,error:storageError } = await db.storage.from(VERIFY_BUCKET).list(folder);
      if (storageError) throw storageError;
      if (!(objects || []).some((x:any)=>x.name===fileName)) return json({ error:"DOCUMENT_UPLOAD_NOT_FOUND" },409);
      return json({ ok:true,document_id:doc.id,review_status:doc.review_status });
    }

    if (action === "delete_verification_document") {
      const documentId=cleanText(body.document_id,64);
      const {data:doc,error}=await db.from("nearer_room_verification_documents")
        .select("id,private_object_path,review_status").eq("id",documentId).eq("uploaded_by",user.id).maybeSingle();
      if (error) throw error;
      if (!doc) return json({ error:"DOCUMENT_NOT_FOUND" },404);
      if (doc.review_status!=="PENDING") return json({ error:"DOCUMENT_ALREADY_REVIEWED" },409);
      const {error:storageError}=await db.storage.from(VERIFY_BUCKET).remove([doc.private_object_path]);
      if (storageError && !String(storageError.message||"").toLowerCase().includes("not found")) throw storageError;
      const {error:deleteError}=await db.from("nearer_room_verification_documents").delete().eq("id",documentId).eq("uploaded_by",user.id);
      if (deleteError) throw deleteError;
      return json({ ok:true,deleted:true });
    }

    if (action === "invite_admin") {
      const roomId = cleanText(body.room_id,64);
      await requireActiveRoom(roomId);
      const invitedUserId = cleanText(body.invited_user_id,64);
      const role = cleanText(body.role,20).toUpperCase();
      if (!roomId || !invitedUserId || !["ADMIN","MODERATOR"].includes(role)) return json({ error:"INVALID_ADMIN_INVITE" },400);
      await requireRoomAdmin(roomId,user.id);
      if (invitedUserId === user.id) return json({ error:"CANNOT_INVITE_SELF" },400);
      const expiresAt = new Date(Date.now()+7*24*60*60*1000).toISOString();
      const { data,error } = await db.from("nearer_room_admin_invites").upsert({
        room_id:roomId,invited_by:user.id,invited_user_id:invitedUserId,
        invited_role:role,invite_status:"PENDING",expires_at:expiresAt
      },{onConflict:"room_id,invited_user_id"}).select("id,room_id,invited_user_id,invited_role,invite_status,expires_at").single();
      if (error) throw error;
      return json({ ok:true,invite:data },201);
    }

    if (action === "accept_admin_invite") {
      const inviteId = cleanText(body.invite_id,64);
      const { data:invite,error } = await db.from("nearer_room_admin_invites")
        .select("id,room_id,invited_user_id,invited_role,invite_status,expires_at")
        .eq("id",inviteId).eq("invited_user_id",user.id).maybeSingle();
      if (error) throw error;
      if (!invite || invite.invite_status!=="PENDING" || Date.parse(invite.expires_at)<=Date.now()) return json({ error:"INVITE_NOT_AVAILABLE" },409);
      await requireActiveRoom(invite.room_id);
      if (invite.invited_role==="ADMIN") {
        const entitlements = await activeEntitlement(user.id);
        if (!entitlements.some((x:any)=>x.premium_admin)) return json({ error:"PREMIUM_ADMIN_PLAN_REQUIRED",message:"An active Premium Admin subscription is required to accept an administrator role." },402);
      }
      const existing = await roomMembership(invite.room_id,user.id);
      if (existing?.role==="OWNER") return json({ error:"ROOM_OWNER_ROLE_PROTECTED" },409);
      if (existing) {
        const { error:updateError } = await db.from("nearer_room_memberships")
          .update({ role:invite.invited_role,member_status:"ACTIVE" }).eq("id",existing.id);
        if (updateError) throw updateError;
      } else {
        const { error:insertError } = await db.from("nearer_room_memberships")
          .insert({ room_id:invite.room_id,user_id:user.id,role:invite.invited_role,member_status:"ACTIVE" });
        if (insertError) throw insertError;
      }
      const { error:updateInviteError } = await db.from("nearer_room_admin_invites")
        .update({ invite_status:"ACCEPTED" }).eq("id",invite.id);
      if (updateInviteError) throw updateInviteError;
      return json({ ok:true,role:invite.invited_role });
    }

    if (action === "transfer_ownership") {
      const roomId = cleanText(body.room_id,64);
      const targetUserId = cleanText(body.target_user_id,64);
      if (!roomId || !targetUserId || targetUserId===user.id) return json({ error:"INVALID_OWNERSHIP_TRANSFER" },400);
      const { data:transfer,error } = await db.rpc("transfer_nearer_room_ownership",{
        p_room_id:roomId,p_current_owner_id:user.id,p_new_owner_id:targetUserId
      });
      if (error) throw error;
      return json(transfer);
    }

    if (action === "moderate_member") {
      const roomId = cleanText(body.room_id,64);
      await requireActiveRoom(roomId);
      const targetUserId = cleanText(body.target_user_id,64);
      const operation = cleanText(body.operation,20).toUpperCase();
      const actor = await requireRoomAdmin(roomId,user.id,true);
      if (!["MUTE","UNMUTE","BAN","UNBAN"].includes(operation) || !targetUserId || targetUserId===user.id) return json({ error:"INVALID_MODERATION_ACTION" },400);
      const target = await roomMembership(roomId,targetUserId);
      if (!target) return json({ error:"ROOM_MEMBER_NOT_FOUND" },404);
      if (target.role==="OWNER" || (actor.role==="MODERATOR" && target.role==="ADMIN")) return json({ error:"ROLE_PROTECTED" },403);
      const nextStatus = operation==="MUTE" ? "MUTED" : operation==="BAN" ? "BANNED" : "ACTIVE";
      const { error } = await db.from("nearer_room_memberships").update({ member_status:nextStatus }).eq("id",target.id);
      if (error) throw error;
      return json({ ok:true,member_status:nextStatus });
    }

    if (action === "create_event") {
      const roomId = cleanText(body.room_id,64);
      await requireActiveRoom(roomId);
      await requireRoomAdmin(roomId,user.id,true);
      const title = cleanText(body.title,140);
      const startsAt = cleanText(body.starts_at,50);
      const endsAt = cleanText(body.ends_at,50);
      if (title.length<3 || !startsAt || Number.isNaN(Date.parse(startsAt)) || (endsAt && Date.parse(endsAt)<=Date.parse(startsAt))) {
        return json({ error:"INVALID_EVENT_DETAILS" },400);
      }
      const { data,error } = await db.from("nearer_room_events").insert({
        room_id:roomId,created_by:user.id,title,
        description:cleanText(body.description,5000),
        event_type:cleanText(body.event_type,60)||"COMMUNITY",
        status:"PUBLISHED",starts_at:new Date(startsAt).toISOString(),
        ends_at:endsAt?new Date(endsAt).toISOString():null
      }).select("id,room_id,title,event_type,status,starts_at,ends_at").single();
      if (error) throw error;
      return json({ ok:true,event:data },201);
    }

    if (action === "create_opportunity") {
      const roomId = cleanText(body.room_id,64);
      await requireActiveRoom(roomId);
      const membership = await roomMembership(roomId,user.id);
      if (!membership || !["ACTIVE","MUTED"].includes(membership.member_status)) return json({ error:"ROOM_MEMBERSHIP_REQUIRED" },403);
      const title = cleanText(body.title,160);
      const type = cleanText(body.opportunity_type,40).toUpperCase();
      if (title.length<3 || !["JOB","INTERNSHIP","SCHOLARSHIP","TRAINING","APPRENTICESHIP","VOLUNTEER","BUSINESS","OTHER"].includes(type)) return json({ error:"INVALID_OPPORTUNITY" },400);
      const { data,error } = await db.from("nearer_room_opportunities").insert({
        room_id:roomId,publisher_user_id:user.id,title,
        description:cleanText(body.description,8000),opportunity_type:type,
        location_id:cleanText(body.location_id,64)||null,
        application_url:cleanText(body.application_url,500)||null,
        expires_at:body.expires_at?new Date(body.expires_at).toISOString():null,
        status:"PENDING_REVIEW"
      }).select("id,title,opportunity_type,status,created_at").single();
      if (error) throw error;
      return json({ ok:true,opportunity:data,notice:"Submitted for community safety review." },201);
    }

    if (action === "create_campaign") {
      const roomId = cleanText(body.room_id,64);
      await requireActiveRoom(roomId);
      await requireRoomAdmin(roomId,user.id);
      const productKey = cleanText(body.product_key,80);
      const { data:product,error:productError } = await db.from("nearer_room_products")
        .select("product_key,purpose,amount,currency,active").eq("product_key",productKey).maybeSingle();
      if (productError) throw productError;
      if (!product || !product.active || product.purpose!=="ROOM_PROMOTION" || Number(product.amount)<=0) return json({ error:"PROMOTION_PRODUCT_NOT_AVAILABLE" },409);
      const startsAt = cleanText(body.starts_at,50);
      const endsAt = cleanText(body.ends_at,50);
      const campaignType = cleanText(body.campaign_type,40)||"FEATURED_ROOM";
      if (!["FEATURED_ROOM","CATEGORY_SPOTLIGHT","LOCAL_FEATURED","STATE_CAMPAIGN","NATIONAL_CAMPAIGN","GLOBAL_CAMPAIGN","LIVE_EVENT"].includes(campaignType)) return json({ error:"INVALID_CAMPAIGN_TYPE" },400);
      if (!startsAt || !endsAt || Number.isNaN(Date.parse(startsAt)) || Date.parse(endsAt)<=Date.parse(startsAt)) return json({ error:"INVALID_CAMPAIGN_WINDOW" },400);
      const targetLocationId = cleanText(body.target_location_id,64)||null;
      if (targetLocationId) {
        const { data:targetLocation,error:targetError } = await db.from("nearer_room_locations").select("id").eq("id",targetLocationId).eq("is_active",true).maybeSingle();
        if (targetError) throw targetError;
        if (!targetLocation) return json({ error:"CAMPAIGN_LOCATION_NOT_FOUND" },404);
      }
      const { data:campaign,error } = await db.from("nearer_room_campaigns").insert({
        room_id:roomId,campaign_type:campaignType,
        placement:cleanText(body.placement,60)||"ROOMS_DISCOVERY",
        status:"PENDING_REVIEW",starts_at:new Date(startsAt).toISOString(),ends_at:new Date(endsAt).toISOString(),
        currency:product.currency,target_location_id:targetLocationId
      }).select("id,room_id,campaign_type,placement,status,starts_at,ends_at").single();
      if (error) throw error;
      const { error:privateError } = await db.from("nearer_room_campaign_private").insert({
        campaign_id:campaign.id,owner_user_id:user.id,budget:product.amount
      });
      if (privateError) {
        await db.from("nearer_room_campaigns").delete().eq("id",campaign.id);
        throw privateError;
      }
      return json({ ok:true,campaign,payment_product_key:product.product_key },201);
    }

    if (action === "payment_initialize") {
      const productKey = cleanText(body.product_key,80);
      const { data:product,error:productError } = await db.from("nearer_room_products")
        .select("product_key,purpose,title,amount,currency,active").eq("product_key",productKey).maybeSingle();
      if (productError) throw productError;
      if (!product || !product.active || Number(product.amount)<=0) return json({ error:"ROOM_PRODUCT_NOT_AVAILABLE" },409);
      const organisationId = cleanText(body.organisation_id,64)||null;
      const roomId = cleanText(body.room_id,64)||null;
      const campaignId = cleanText(body.campaign_id,64)||null;
      if (product.purpose==="OFFICIAL_REGISTRATION") {
        const { data:owned,error } = await db.from("nearer_room_organisation_private")
          .select("organisation_id").eq("organisation_id",organisationId).eq("owner_user_id",user.id).maybeSingle();
        if (error) throw error;
        if (!owned) return json({ error:"ORGANISATION_OWNER_MISMATCH" },403);
        const { data:docs,error:docsError } = await db.from("nearer_room_verification_documents")
          .select("private_object_path,review_status").eq("organisation_id",organisationId).eq("uploaded_by",user.id);
        if (docsError) throw docsError;
        if (!docs?.length) return json({ error:"VERIFICATION_DOCUMENT_REQUIRED" },409);
        if (!docs.some((d:any)=>d.review_status==="APPROVED")) return json({ error:"DOCUMENT_APPROVAL_REQUIRED",message:"A valid registration document must be approved before payment." },409);
        if (docs.some((d:any)=>d.review_status==="PENDING")) return json({ error:"DOCUMENT_REVIEW_PENDING" },409);
        const { data:objects,error:storageError } = await db.storage.from(VERIFY_BUCKET).list(organisationId+"/"+user.id);
        if (storageError) throw storageError;
        const uploadedNames = new Set((objects || []).map((x:any)=>x.name));
        const hasApprovedUploadedDocument = docs.some((d:any)=>d.review_status==="APPROVED" && uploadedNames.has(d.private_object_path.split("/").pop()));
        if (!hasApprovedUploadedDocument) return json({ error:"APPROVED_VERIFICATION_DOCUMENT_NOT_FOUND" },409);
      }
      if (product.purpose==="ROOM_PROMOTION") {
        const { data:owned,error } = await db.from("nearer_room_campaign_private")
          .select("campaign_id").eq("campaign_id",campaignId).eq("owner_user_id",user.id).maybeSingle();
        if (error) throw error;
        if (!owned) return json({ error:"CAMPAIGN_OWNER_MISMATCH" },403);
      }
      const reference = "NR-"+crypto.randomUUID().replaceAll("-","").slice(0,28);
      const idempotencyKey = user.id+":"+productKey+":"+crypto.randomUUID();
      const metadata = { product_key:product.product_key, campaign_id:campaignId, organisation_id:organisationId };
      const { data:payment,error:paymentError } = await db.from("nearer_room_payments").insert({
        user_id:user.id,room_id:roomId,organisation_id:organisationId,
        purpose:product.purpose,provider:"PAYSTACK",reference,
        amount:product.amount,currency:product.currency,payment_status:"INITIALIZED",
        idempotency_key:idempotencyKey,metadata
      }).select("id,reference,amount,currency,purpose").single();
      if (paymentError) throw paymentError;
      try {
        const initialized = await paystack("/transaction/initialize",{
          email:user.email,amount:Math.round(Number(product.amount)*100),currency:product.currency,reference,
          metadata:{ user_id:user.id,payment_id:payment.id,product_key:product.product_key,purpose:product.purpose,campaign_id:campaignId,organisation_id:organisationId }
        });
        return json({ ok:true,payment,authorization_url:initialized.data?.authorization_url,access_code:initialized.data?.access_code });
      } catch (error) {
        await db.from("nearer_room_payments").update({payment_status:"FAILED"}).eq("id",payment.id);
        throw error;
      }
    }

    if (action === "payment_verify") {
      const reference = cleanText(body.reference,100);
      if (!reference) return json({ error:"PAYMENT_REFERENCE_REQUIRED" },400);
      const { data:payment,error:paymentError } = await db.from("nearer_room_payments")
        .select("id,user_id,reference,purpose,amount,currency,payment_status,metadata")
        .eq("reference",reference).eq("user_id",user.id).maybeSingle();
      if (paymentError) throw paymentError;
      if (!payment) return json({ error:"PAYMENT_NOT_FOUND" },404);
      const verified = await paystack("/transaction/verify/"+encodeURIComponent(reference));
      const d = verified.data || {};
      if (d.status!=="success") {
        await db.from("nearer_room_payments").update({payment_status:"FAILED"}).eq("id",payment.id).in("payment_status",["INITIALIZED","PENDING"]);
        return json({ error:"PAYMENT_NOT_SUCCESSFUL",status:d.status||"failed" },402);
      }
      const paidAmount = Number(d.amount||0)/100;
      if (Math.abs(paidAmount-Number(payment.amount))>0.001 || String(d.currency||"").toUpperCase()!==String(payment.currency).toUpperCase()) {
        return json({ error:"PAYMENT_AMOUNT_OR_CURRENCY_MISMATCH" },409);
      }
      if (d.metadata?.user_id && String(d.metadata.user_id)!==String(user.id)) return json({ error:"PAYMENT_USER_MISMATCH" },409);
      if (d.metadata?.payment_id && String(d.metadata.payment_id)!==String(payment.id)) return json({ error:"PAYMENT_METADATA_MISMATCH" },409);
      if (d.metadata?.product_key && String(d.metadata.product_key)!==String(payment.metadata?.product_key||"")) return json({ error:"PAYMENT_PRODUCT_MISMATCH" },409);
      if (d.metadata?.purpose && String(d.metadata.purpose)!==String(payment.purpose)) return json({ error:"PAYMENT_PURPOSE_MISMATCH" },409);
      const { data:completed,error:completeError } = await db.rpc("complete_nearer_room_payment",{
        p_reference:reference,p_user_id:user.id,p_provider_transaction_id:String(d.id||""),
        p_amount:paidAmount,p_currency:String(d.currency||payment.currency),p_metadata:{channel:d.channel||"PAYSTACK",status:d.status}
      });
      if (completeError) throw completeError;
      return json({ ok:true,verified:true,reference,result:completed });
    }

    if (action === "follow_room") {
      const roomId = cleanText(body.room_id,64);
      await requireActiveRoom(roomId);
      const { error } = await db.from("nearer_room_follows").upsert({user_id:user.id,room_id:roomId},{onConflict:"user_id,room_id"});
      if (error) throw error;
      return json({ ok:true,following:true });
    }

    if (action === "save_item") {
      const roomId = cleanText(body.room_id,64);
      const itemType = cleanText(body.item_type,32).toUpperCase();
      const itemKey = cleanText(body.item_key,120);
      if (!roomId || !itemKey || !["MESSAGE","ANNOUNCEMENT","EVENT","RESOURCE","HIGHLIGHT"].includes(itemType)) return json({ error:"INVALID_SAVED_ITEM" },400);
      const membership = await roomMembership(roomId,user.id);
      if (!membership || !["ACTIVE","MUTED"].includes(membership.member_status)) return json({ error:"ROOM_MEMBERSHIP_REQUIRED" },403);
      const { error } = await db.from("nearer_room_saved_items").upsert({
        user_id:user.id,room_id:roomId,item_type:itemType,item_key:itemKey,
        title:cleanText(body.title,160),content_snapshot:body.content_snapshot||{}
      },{onConflict:"user_id,room_id,item_type,item_key"});
      if (error) throw error;
      return json({ ok:true,saved:true });
    }

    if (action === "live_token") {
      return json({ error:"LIVE_MEDIA_PROVIDER_NOT_CONFIGURED",message:"The Rooms voice/video media provider is not connected yet." },503);
    }

    return json({ error:"UNKNOWN_ACTION" },400);
  } catch (error) {
    const status = Number((error as any)?.status) || 500;
    const message = error instanceof Error ? error.message : "ROOMS_ERROR";
    return json({ error:message },status);
  }
});
