-- Create NeaRer-managed permanent topic/language rooms and one public room for each indexed place.
-- Members join these rooms freely; member-created rooms remain a separate paid product.
create unique index if not exists nearer_rooms_one_location_room_idx
 on public.nearer_rooms(location_id)
 where room_kind='LOCATION' and location_id is not null;

insert into public.nearer_rooms(slug,name,description,category,room_kind,status,is_public,audience_scope)
values
('education-hub','Education Hub','Study, learning resources, questions and education conversations.','Education','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('business-hub','Business Hub','Business ideas, practical advice, partnerships and opportunities.','Business','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('sports-arena','Sports Arena','Sports conversations, teams, competitions and fan communities.','Sports','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('football-lounge','Football Lounge','Football fans discuss matches, clubs, players and football culture.','Sports','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('movies-nollywood','Movies & Nollywood','Talk about Nollywood, films, series, actors and cinema.','Movies','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('music-lounge','Music Lounge','Discover music, discuss artists and share recommendations.','Music','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('lifestyle-circle','Lifestyle Circle','Everyday interests, style, hobbies and life conversations.','Lifestyle','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('everyday-life','Everyday Life','Open conversations about daily experiences and ideas.','Everyday Life','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('technology-innovation','Technology & Innovation','Technology, products, digital skills and innovation.','Technology','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('gaming-community','Gaming Community','Games, gaming culture, challenges and player discussions.','Gaming','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('faith-spirituality','Faith & Spirituality','Respectful conversations about faith, spirituality and life.','Faith & Spirituality','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('relationships-life','Relationships & Life','Healthy conversations about relationships, friendship and family.','Relationships','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('careers-jobs','Careers & Jobs','Career growth, work experiences and job-search discussions.','Careers & Jobs','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('community-help','Community Help','Ask questions, share recommendations and help other members.','Community Help','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('travel-adventure','Travel & Adventure','Travel experiences, destinations and practical tips.','Travel','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('health-wellness','Health & Wellness','General wellbeing, healthy habits and wellness conversations.','Health & Wellness','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('parenting-family','Parenting & Family','Parenting experiences, family life and shared learning.','Parenting','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('politics-society','Politics & Society','Respectful civic, public policy and society discussions.','Politics & Society','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('food-culture','Food & Culture','Food, recipes, culture and traditions from around the world.','Food & Culture','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('language-culture','Language & Culture','Language practice, culture, traditions and cultural exchange.','Language & Culture','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('campus-life','Campus Life','Campus conversations, student life and university experiences.','School & Campus','CAMPUS','ACTIVE',true,'GLOBAL'),
('student-community','Student Community','Study groups, student questions and peer support.','School & Campus','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('african-diaspora','African Diaspora','Connect with Africans and friends of Africa around the world.','Local Communities','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('nigeria-lounge','Nigeria Lounge','A public community for conversations about Nigeria.','Local Communities','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('entrepreneurs-network','Entrepreneurs Network','Build connections with founders and business owners.','Business','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('startup-tech-founders','Startup & Tech Founders','Startups, product building, technology and founder stories.','Technology','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('books-learning','Books & Learning','Books, reading, learning and knowledge sharing.','Education','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('scholarships-study','Scholarships & Study','Scholarships, admissions, exams and study opportunities.','Education','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('local-business-owners','Local Business Owners','Small businesses, customers, local trade and services.','Business','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('creators-influencers','Creators & Influencers','Content creators, storytelling, media and creator growth.','Entertainment','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('science-discovery','Science & Discovery','Science, discoveries, ideas and curiosity.','Education','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('fashion-beauty','Fashion & Beauty','Fashion, beauty, design and personal style.','Lifestyle','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('art-design','Art & Design','Art, creativity, photography and design.','Entertainment','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('movies-series','Movies & Series','Film reviews, series recommendations and screen culture.','Movies','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('music-artists','Music Artists & Producers','Music creation, production, performance and collaboration.','Music','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('fitness-sports','Fitness & Sports','Fitness routines, sports participation and healthy activity.','Sports','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('faith-questions','Faith Questions','Ask respectful questions and exchange perspectives about faith.','Faith & Spirituality','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('parents-teachers','Parents & Teachers','Education, parenting, teachers and school communities.','School & Campus','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('new-in-town','New in Town','Meet people and get local recommendations when moving somewhere new.','Local Communities','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('general-discussion','General Discussion','A friendly open room for topics that do not fit elsewhere.','Everyday Life','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('local-communities','Local Communities','Meet people, share local information and build neighbourhood connections.','Local Communities','PLATFORM_COMMUNITY','ACTIVE',true,'GLOBAL'),
('language-english','English Practice','Practise English and meet people who enjoy language learning.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-pidgin','Nigerian Pidgin Lounge','Talk in Nigerian Pidgin and share language and culture.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-yoruba','Yoruba Conversations','Speak Yoruba, learn expressions and share culture.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-igbo','Igbo Conversations','Speak Igbo, learn expressions and share culture.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-hausa','Hausa Conversations','Speak Hausa, learn expressions and share culture.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-tiv','Tiv Conversations','Speak Tiv and share language and culture.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-efik','Efik Conversations','Speak Efik and share language and culture.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-edo','Edo Conversations','Speak Edo and share language and culture.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-french','French Practice','Practise French and meet language learners.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL'),
('language-swahili','Swahili Practice','Practise Swahili and meet language learners.','Language & Culture','LANGUAGE','ACTIVE',true,'GLOBAL')
on conflict (slug) do nothing;

insert into public.nearer_rooms(slug,name,description,category,room_kind,status,is_public,audience_scope,location_id)
select
 'place-'||l.slug||'-'||left(replace(l.id::text,'-',''),8),
 l.name||' Community',
 'A public NeaRer community for people connected to '||l.name||
 case when p.name is null then '' else ', '||p.name end||
 '. Meet people, discuss local events and share recommendations.',
 'Local Communities','LOCATION','ACTIVE',true,
 case l.level when 'COUNTRY' then 'COUNTRY' when 'STATE' then 'STATE'
      when 'LGA' then 'LOCAL_GOVERNMENT' when 'NEIGHBOURHOOD' then 'NEIGHBOURHOOD'
      else 'GLOBAL' end,
 l.id
from public.nearer_room_locations l
left join public.nearer_room_locations p on p.id=l.parent_id
where l.is_active and l.level in ('COUNTRY','STATE','LGA','NEIGHBOURHOOD')
on conflict do nothing;
