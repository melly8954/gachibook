-- 크기를 줄인 사진 두 장을 만들었는지 (007 data-model 2장). 이미 있는 사진은 만들지 않았으므로 false로 남음
alter table stored_image add column resized boolean not null default false;
