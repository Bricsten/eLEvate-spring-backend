create table if not exists course_assignments (
    id uuid primary key,
    course_id uuid not null,
    learner_id uuid not null,
    assigned_by_id uuid not null,
    status varchar(32) not null,
    progress integer not null default 0,
    due_date date,
    completed_at timestamp with time zone,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null,
    constraint uk_course_assignments_course_learner unique (course_id, learner_id),
    constraint fk_course_assignments_course foreign key (course_id) references courses(id) on delete cascade,
    constraint fk_course_assignments_learner foreign key (learner_id) references users(id) on delete cascade,
    constraint fk_course_assignments_assigned_by foreign key (assigned_by_id) references users(id) on delete restrict
);

create index if not exists idx_course_assignments_course_id on course_assignments(course_id);
create index if not exists idx_course_assignments_learner_id on course_assignments(learner_id);
