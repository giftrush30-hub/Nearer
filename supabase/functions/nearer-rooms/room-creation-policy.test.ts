import {
  canCreateMemberRoom,
  canSendRoomMessage,
  getRoomCreationAllowance,
  isValidRoomName,
  isRoomLocationLevelValid,
  normalizeRoomName,
} from "./room-creation-policy.ts";

Deno.test("room names are normalized and bounded", () => {
  if (normalizeRoomName("  Lagos   Tech ") !== "Lagos Tech") throw new Error("normalization failed");
  if (!isValidRoomName("Ikotun Football")) throw new Error("valid room name rejected");
  for (const value of ["ab", "   ", "___", ".hidden", "x".repeat(49)]) {
    if (isValidRoomName(value)) throw new Error("invalid room name accepted: " + value);
  }
});

Deno.test("no member room can be created without an active paid entitlement", () => {
  if (canCreateMemberRoom([], 0)) throw new Error("creation allowed without entitlement");
  if (canCreateMemberRoom([{ room_creation_active: false, max_rooms: 1 }], 0)) {
    throw new Error("inactive entitlement granted creation");
  }
});

Deno.test("single-room entitlement allows exactly one owned room", () => {
  const plans = [{ room_creation_active: true, max_rooms: 1, multi_room: false }];
  if (!canCreateMemberRoom(plans, 0)) throw new Error("first room should be allowed");
  if (canCreateMemberRoom(plans, 1)) throw new Error("second room should be denied");
});

Deno.test("multi-room entitlement enforces its configured allowance", () => {
  const plans = [{ room_creation_active: true, max_rooms: 5, multi_room: true }];
  if (!canCreateMemberRoom(plans, 4)) throw new Error("fifth room should be allowed");
  if (canCreateMemberRoom(plans, 5)) throw new Error("sixth room should be denied");
  if (!getRoomCreationAllowance(plans).multiRoomEnabled) throw new Error("multi-room flag missing");
});

Deno.test("separate paid creator entitlements add their room allowances", () => {
  const plans = [
    { room_creation_active: true, max_rooms: 1 },
    { room_creation_active: true, max_rooms: 1 },
    { room_creation_active: false, max_rooms: 50 },
  ];
  if (getRoomCreationAllowance(plans).maxRooms !== 2) throw new Error("inactive plan was counted or active allowances were not summed");
  if (!canCreateMemberRoom(plans, 1)) throw new Error("second purchased room should be allowed");
  if (canCreateMemberRoom(plans, 2)) throw new Error("allowance overflow was accepted");
});

Deno.test("invalid owned-room counts are rejected", () => {
  const plans = [{ room_creation_active: true, max_rooms: 5 }];
  if (canCreateMemberRoom(plans, -1)) throw new Error("negative count accepted");
  if (canCreateMemberRoom(plans, 1.5)) throw new Error("fractional count accepted");
});

Deno.test("local room scopes must match a real catalogue location level", () => {
  if (!isRoomLocationLevelValid("COUNTRY", "COUNTRY")) throw new Error("country location rejected");
  if (!isRoomLocationLevelValid("LOCAL_GOVERNMENT", "LGA")) throw new Error("LGA location rejected");
  if (!isRoomLocationLevelValid("NEIGHBOURHOOD", "NEIGHBOURHOOD")) throw new Error("neighbourhood location rejected");
  if (isRoomLocationLevelValid("STATE", "LGA")) throw new Error("LGA accepted as state");
  if (isRoomLocationLevelValid("CITY", "COUNTRY")) throw new Error("country accepted as city");
  if (!isRoomLocationLevelValid("GLOBAL", "COUNTRY")) throw new Error("global scope should not constrain optional location levels");
});

Deno.test("muted members can read but cannot send room messages", () => {
  if (!canSendRoomMessage("ACTIVE")) throw new Error("active member should be able to send");
  for (const status of ["MUTED", "BANNED", "LEFT", "PENDING", "", null, undefined]) {
    if (canSendRoomMessage(status)) throw new Error("non-active member was allowed to send: " + status);
  }
});
