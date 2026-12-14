export type RoomCreationEntitlement = {
  room_creation_active?: boolean;
  max_rooms?: number | string | null;
  multi_room?: boolean;
};

export function normalizeRoomName(value: string): string {
  return value.trim().replace(/\s+/g, " ");
}

export function isValidRoomName(value: string): boolean {
  const name = normalizeRoomName(value);
  return name.length >= 3 &&
    name.length <= 48 &&
    !name.startsWith(".") &&
    !name.startsWith("_") &&
    /[\p{L}\p{N}]/u.test(name);
}

export function getRoomCreationAllowance(entitlements: RoomCreationEntitlement[]) {
  const active = entitlements.filter((item) => item.room_creation_active === true);
  const maxRooms = active.reduce((total, item) => {
    const value = Number(item.max_rooms ?? 0);
    return total + (Number.isFinite(value) ? Math.max(0, Math.floor(value)) : 0);
  }, 0);
  return {
    active,
    maxRooms,
    multiRoomEnabled: active.some((item) => item.multi_room === true),
  };
}

export function canCreateMemberRoom(
  entitlements: RoomCreationEntitlement[],
  existingOwnedRooms: number,
): boolean {
  if (!Number.isInteger(existingOwnedRooms) || existingOwnedRooms < 0) return false;
  const allowance = getRoomCreationAllowance(entitlements);
  return allowance.active.length > 0 &&
    allowance.maxRooms > 0 &&
    existingOwnedRooms < allowance.maxRooms;
}

const scopeLocationLevels: Record<string, string> = {
  COUNTRY: "COUNTRY",
  STATE: "STATE",
  CITY: "CITY",
  LOCAL_GOVERNMENT: "LGA",
  NEIGHBOURHOOD: "NEIGHBOURHOOD",
};

export function isRoomLocationLevelValid(scope: string, locationLevel: string): boolean {
  const requiredLevel = scopeLocationLevels[scope];
  return requiredLevel === undefined || requiredLevel === locationLevel;
}

/** Only active members may publish; muted members may still read the room. */
export function canSendRoomMessage(memberStatus: string | null | undefined): boolean {
  return memberStatus === "ACTIVE";
}
